package com.foldstudio.wallpaper.data

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import com.foldstudio.wallpaper.model.CadenceInterval
import com.foldstudio.wallpaper.model.DEFAULT_COLLECTION_ID
import com.foldstudio.wallpaper.model.DeviceDimensionProfile
import com.foldstudio.wallpaper.model.FoldDisplayTarget
import com.foldstudio.wallpaper.model.NextWallpaperSelection
import com.foldstudio.wallpaper.model.PictureAlignment
import com.foldstudio.wallpaper.model.RotationScheduleConfig
import com.foldstudio.wallpaper.model.ScaleMode
import com.foldstudio.wallpaper.model.ScreenDimensions
import com.foldstudio.wallpaper.model.WallpaperCollection
import com.foldstudio.wallpaper.model.WallpaperDestination
import com.foldstudio.wallpaper.model.WallpaperItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.Locale
import java.util.UUID
import kotlin.math.max
import kotlin.random.Random

class WallpaperRepository private constructor(context: Context) {

    private val appContext = context.applicationContext
    private val stateFile = File(appContext.filesDir, STATE_FILE_NAME)
    private val userDir = File(appContext.filesDir, USER_WALLPAPERS_DIR).apply { mkdirs() }
    private val lock = Any()

    private val _collections = MutableStateFlow<List<WallpaperCollection>>(emptyList())
    val collections: StateFlow<List<WallpaperCollection>> = _collections.asStateFlow()

    private val _items = MutableStateFlow<List<WallpaperItem>>(emptyList())
    val items: StateFlow<List<WallpaperItem>> = _items.asStateFlow()

    private val _scheduleConfig = MutableStateFlow(RotationScheduleConfig())
    val scheduleConfig: StateFlow<RotationScheduleConfig> = _scheduleConfig.asStateFlow()

    private val _importProgress = MutableStateFlow<String?>(null)
    val importProgress: StateFlow<String?> = _importProgress.asStateFlow()

    init {
        loadFromDiskOrSeed()
    }

    private fun loadFromDiskOrSeed() {
        synchronized(lock) {
            if (!stateFile.exists()) {
                val samples = SampleArtGenerator.ensureSampleWallpapers(appContext)
                val defaultCol = WallpaperCollection(
                    id = DEFAULT_COLLECTION_ID,
                    name = "Default Collection",
                    createdAtEpochMillis = System.currentTimeMillis(),
                    items = samples,
                    currentWallpaperId = samples.firstOrNull()?.id
                )
                _collections.value = listOf(defaultCol)
                applyActiveCollectionStateLocked(defaultCol, RotationScheduleConfig())
                persistLocked()
                return
            }

            try {
                val json = JSONObject(stateFile.readText())
                val loadedConfig = json.optJSONObject("schedule")?.let(::parseSchedule)
                    ?: RotationScheduleConfig()

                val collectionsArray = json.optJSONArray("collections")
                val loadedCollections = if (collectionsArray != null && collectionsArray.length() > 0) {
                    buildList {
                        for (i in 0 until collectionsArray.length()) {
                            add(parseCollection(collectionsArray.getJSONObject(i), i))
                        }
                    }
                } else {
                    val itemsArray = json.optJSONArray("items") ?: JSONArray()
                    val legacyItems = buildList {
                        for (i in 0 until itemsArray.length()) {
                            add(parseItem(itemsArray.getJSONObject(i), i))
                        }
                    }.sortedBy { it.orderIndex }.ifEmpty {
                        SampleArtGenerator.ensureSampleWallpapers(appContext)
                    }
                    listOf(
                        WallpaperCollection(
                            id = DEFAULT_COLLECTION_ID,
                            name = "Default Collection",
                            createdAtEpochMillis = System.currentTimeMillis(),
                            items = legacyItems,
                            connectedFolderUri = loadedConfig.connectedFolderUri,
                            connectedFolderName = loadedConfig.connectedFolderName,
                            currentWallpaperId = loadedConfig.currentWallpaperId
                                ?: legacyItems.firstOrNull()?.id
                        )
                    )
                }

                _collections.value = loadedCollections
                val activeCol = resolveActiveCollection(loadedCollections, loadedConfig.activeCollectionId)
                    ?: loadedCollections.first()
                applyActiveCollectionStateLocked(activeCol, loadedConfig)
                persistLocked()
            } catch (_: Exception) {
                val samples = SampleArtGenerator.ensureSampleWallpapers(appContext)
                val defaultCol = WallpaperCollection(
                    id = DEFAULT_COLLECTION_ID,
                    name = "Default Collection",
                    createdAtEpochMillis = System.currentTimeMillis(),
                    items = samples,
                    currentWallpaperId = samples.firstOrNull()?.id
                )
                _collections.value = listOf(defaultCol)
                applyActiveCollectionStateLocked(defaultCol, RotationScheduleConfig())
                persistLocked()
            }
        }
    }

    suspend fun importUris(uris: List<Uri>): List<WallpaperItem> = withContext(Dispatchers.IO) {
        if (uris.isEmpty()) return@withContext emptyList()
        val imported = mutableListOf<WallpaperItem>()
        val now = System.currentTimeMillis()

        try {
            uris.forEachIndexed { idx, uri ->
                _importProgress.value = "Importing ${idx + 1} of ${uris.size}..."
                runCatching {
                    appContext.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
                val savedFile = copyAndNormalizeUri(uri) ?: return@forEachIndexed
                val title = queryDisplayName(uri) ?: "Wallpaper ${_items.value.size + 1}"
                val item = WallpaperItem(
                    id = "usr_${UUID.randomUUID()}",
                    uriString = savedFile.toURI().toString(),
                    title = title,
                    addedAtEpochMillis = now + idx,
                    orderIndex = _items.value.size,
                    enabled = true,
                    separateFoldAlignments = true,
                    coverAlignment = PictureAlignment(),
                    mainAlignment = PictureAlignment(),
                    sourceUri = uri.toString()
                )
                appendImportedItem(item)
                imported.add(item)
            }
        } finally {
            _importProgress.value = null
        }
        imported
    }

    suspend fun importFromFolderTree(treeUri: Uri): List<WallpaperItem> = withContext(Dispatchers.IO) {
        _importProgress.value = "Scanning folder..."
        val imported = mutableListOf<WallpaperItem>()
        try {
            runCatching {
                appContext.contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }

            val folderName = queryTreeFolderName(treeUri) ?: "Connected Folder"
            val rootDocId = runCatching {
                DocumentsContract.getTreeDocumentId(treeUri)
            }.getOrNull() ?: return@withContext emptyList()

            val discovered = mutableListOf<Pair<Uri, String?>>()
            collectImageDocumentsFromTree(
                treeUri = treeUri,
                parentDocId = rootDocId,
                depth = 0,
                out = discovered
            )

            val isSameFolder = _scheduleConfig.value.connectedFolderUri == treeUri.toString()
            val existingSourceUris = if (isSameFolder) {
                _items.value.mapNotNullTo(mutableSetOf()) { it.sourceUri }
            } else {
                emptySet()
            }

            synchronized(lock) {
                syncActiveCollectionItemsLocked(
                    updatedItems = _items.value,
                    updatedFolderUri = treeUri.toString(),
                    updatedFolderName = folderName
                )
            }

            val now = System.currentTimeMillis()
            discovered.forEachIndexed { idx, (docUri, rawName) ->
                val docUriString = docUri.toString()
                if (docUriString in existingSourceUris) return@forEachIndexed

                _importProgress.value = "Importing ${idx + 1} of ${discovered.size} from $folderName..."
                val savedFile = copyAndNormalizeUri(docUri) ?: return@forEachIndexed
                val cleanTitle = rawName?.substringBeforeLast('.')?.takeIf { it.isNotBlank() }
                    ?: queryDisplayName(docUri)
                    ?: "Folder Image ${_items.value.size + 1}"

                val item = WallpaperItem(
                    id = "usr_${UUID.randomUUID()}",
                    uriString = savedFile.toURI().toString(),
                    title = cleanTitle,
                    addedAtEpochMillis = now + idx,
                    orderIndex = _items.value.size,
                    enabled = true,
                    separateFoldAlignments = true,
                    coverAlignment = PictureAlignment(),
                    mainAlignment = PictureAlignment(),
                    sourceUri = docUriString
                )
                appendImportedItem(item)
                imported.add(item)
            }
        } finally {
            _importProgress.value = null
        }

        imported
    }

    private fun appendImportedItem(item: WallpaperItem) {
        synchronized(lock) {
            val updated = reindex(_items.value + item)
            syncActiveCollectionItemsLocked(updatedItems = updated)
        }
    }

    fun createCollection(name: String, includeStarterSamples: Boolean = false): WallpaperCollection {
        synchronized(lock) {
            val cleanName = name.trim().ifBlank { "Collection ${_collections.value.size + 1}" }
            val now = System.currentTimeMillis()
            val initialItems = if (includeStarterSamples) {
                SampleArtGenerator.ensureSampleWallpapers(appContext)
            } else {
                emptyList()
            }
            val newCol = WallpaperCollection(
                id = "col_${UUID.randomUUID()}",
                name = cleanName,
                createdAtEpochMillis = now,
                items = initialItems,
                currentWallpaperId = initialItems.firstOrNull()?.id
            )
            _collections.value = _collections.value + newCol
            applyActiveCollectionStateLocked(newCol, _scheduleConfig.value)
            persistLocked()
            return newCol
        }
    }

    fun selectCollection(collectionId: String) {
        synchronized(lock) {
            val target = _collections.value.firstOrNull { it.id == collectionId } ?: return
            applyActiveCollectionStateLocked(target, _scheduleConfig.value)
            persistLocked()
        }
    }

    fun renameCollection(collectionId: String, newName: String) {
        val clean = newName.trim()
        if (clean.isBlank()) return
        synchronized(lock) {
            _collections.value = _collections.value.map { col ->
                if (col.id == collectionId) col.copy(name = clean) else col
            }
            persistLocked()
        }
    }

    fun deleteCollection(collectionId: String) {
        synchronized(lock) {
            val toDelete = _collections.value.firstOrNull { it.id == collectionId } ?: return
            val remaining = _collections.value.filterNot { it.id == collectionId }
            val referencedUris = remaining.flatMap { col -> col.items.map { it.uriString } }.toSet()
            toDelete.items.forEach { item ->
                if (item.id.startsWith("usr_") && item.uriString !in referencedUris) {
                    deleteOwnedImageFile(item.uriString)
                }
            }
            if (remaining.isEmpty()) {
                val fresh = WallpaperCollection(
                    id = DEFAULT_COLLECTION_ID,
                    name = "Default Collection",
                    createdAtEpochMillis = System.currentTimeMillis()
                )
                _collections.value = listOf(fresh)
                applyActiveCollectionStateLocked(fresh, _scheduleConfig.value)
            } else {
                _collections.value = remaining
                if (_scheduleConfig.value.activeCollectionId == collectionId) {
                    applyActiveCollectionStateLocked(remaining.first(), _scheduleConfig.value)
                }
            }
            persistLocked()
        }
    }

    private fun applyActiveCollectionStateLocked(
        activeCol: WallpaperCollection,
        baseConfig: RotationScheduleConfig
    ) {
        val sortedItems = activeCol.items.sortedBy { it.orderIndex }
        val validCurrentId = activeCol.currentWallpaperId
            ?.takeIf { id -> sortedItems.any { it.id == id } }
            ?: sortedItems.firstOrNull()?.id
        _items.value = sortedItems
        _scheduleConfig.value = baseConfig.copy(
            activeCollectionId = activeCol.id,
            currentWallpaperId = validCurrentId,
            connectedFolderUri = activeCol.connectedFolderUri,
            connectedFolderName = activeCol.connectedFolderName
        )
    }

    private fun syncActiveCollectionItemsLocked(
        updatedItems: List<WallpaperItem>,
        updatedFolderUri: String? = _scheduleConfig.value.connectedFolderUri,
        updatedFolderName: String? = _scheduleConfig.value.connectedFolderName,
        updatedCurrentWallpaperId: String? = _scheduleConfig.value.currentWallpaperId
    ) {
        val activeId = _scheduleConfig.value.activeCollectionId
        val validCurrentId = updatedCurrentWallpaperId
            ?.takeIf { id -> updatedItems.any { it.id == id } }
            ?: updatedItems.firstOrNull()?.id

        val validEnabledIds = updatedItems.filter { it.enabled }.mapTo(mutableSetOf()) { it.id }
        _items.value = updatedItems
        _collections.value = _collections.value.map { col ->
            if (col.id == activeId) {
                col.copy(
                    items = updatedItems,
                    connectedFolderUri = updatedFolderUri,
                    connectedFolderName = updatedFolderName,
                    currentWallpaperId = validCurrentId,
                    shuffleQueueIds = col.shuffleQueueIds.filter { it in validEnabledIds }
                )
            } else {
                col
            }
        }
        _scheduleConfig.value = _scheduleConfig.value.copy(
            currentWallpaperId = validCurrentId,
            connectedFolderUri = updatedFolderUri,
            connectedFolderName = updatedFolderName
        )
        persistLocked()
    }

    private fun deleteOwnedImageFile(uriString: String) {
        runCatching {
            val file = File(Uri.parse(uriString).path ?: "")
            if (file.exists() && file.parentFile?.name == USER_WALLPAPERS_DIR) {
                file.delete()
            }
        }
    }

    suspend fun syncConnectedFolder(): List<WallpaperItem> {
        val uriStr = _scheduleConfig.value.connectedFolderUri ?: return emptyList()
        return importFromFolderTree(Uri.parse(uriStr))
    }

    private fun queryTreeFolderName(treeUri: Uri): String? {
        return runCatching {
            val docId = DocumentsContract.getTreeDocumentId(treeUri)
            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
            appContext.contentResolver.query(
                docUri,
                arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
        }.getOrNull()
    }

    private fun collectImageDocumentsFromTree(
        treeUri: Uri,
        parentDocId: String,
        depth: Int,
        out: MutableList<Pair<Uri, String?>>
    ) {
        if (depth > MAX_FOLDER_DEPTH) return
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE
        )
        runCatching {
            appContext.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)

                while (cursor.moveToNext()) {
                    if (idCol < 0) continue
                    val docId = cursor.getString(idCol) ?: continue
                    val displayName = if (nameCol >= 0) cursor.getString(nameCol) else null
                    val mimeType = if (mimeCol >= 0) cursor.getString(mimeCol) else null

                    if (mimeType == DocumentsContract.Document.MIME_TYPE_DIR) {
                        if (depth < MAX_FOLDER_DEPTH) {
                            collectImageDocumentsFromTree(treeUri, docId, depth + 1, out)
                        }
                    } else if (isImageDocument(mimeType, displayName, docId)) {
                        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                        out.add(docUri to displayName)
                    }
                }
            }
        }
    }

    fun loadStarterSamples(): List<WallpaperItem> {
        synchronized(lock) {
            val current = _items.value
            val existingIds = current.mapTo(mutableSetOf()) { it.id }
            val generated = SampleArtGenerator.ensureSampleWallpapers(
                appContext,
                startOrderIndex = current.size
            )
            val toAdd = generated.filter { it.id !in existingIds }
            val updated = if (toAdd.isNotEmpty()) {
                reindex(current + toAdd)
            } else if (current.isEmpty()) {
                generated
            } else {
                current
            }
            syncActiveCollectionItemsLocked(updatedItems = updated)
            return updated
        }
    }

    fun updateItemAlignment(
        itemId: String,
        target: FoldDisplayTarget,
        alignment: PictureAlignment
    ) {
        synchronized(lock) {
            val updated = _items.value.map { item ->
                if (item.id == itemId) item.withAlignmentFor(target, alignment) else item
            }
            syncActiveCollectionItemsLocked(updatedItems = updated)
        }
    }

    fun toggleSeparateFoldAlignments(itemId: String, separate: Boolean) {
        synchronized(lock) {
            val updated = _items.value.map { item ->
                if (item.id != itemId) {
                    item
                } else if (separate) {
                    item.copy(separateFoldAlignments = true)
                } else {
                    item.copy(
                        separateFoldAlignments = false,
                        mainAlignment = item.coverAlignment
                    )
                }
            }
            syncActiveCollectionItemsLocked(updatedItems = updated)
        }
    }

    fun copyCoverToMain(itemId: String) {
        synchronized(lock) {
            val updated = _items.value.map { item ->
                if (item.id == itemId) item.copy(mainAlignment = item.coverAlignment) else item
            }
            syncActiveCollectionItemsLocked(updatedItems = updated)
        }
    }

    fun copyMainToCover(itemId: String) {
        synchronized(lock) {
            val updated = _items.value.map { item ->
                if (item.id == itemId) item.copy(coverAlignment = item.mainAlignment) else item
            }
            syncActiveCollectionItemsLocked(updatedItems = updated)
        }
    }

    fun toggleItemEnabled(itemId: String) {
        synchronized(lock) {
            val updated = _items.value.map { item ->
                if (item.id == itemId) item.copy(enabled = !item.enabled) else item
            }
            syncActiveCollectionItemsLocked(updatedItems = updated)
        }
    }

    fun removeItem(itemId: String) {
        synchronized(lock) {
            val target = _items.value.firstOrNull { it.id == itemId }
            val remaining = reindex(_items.value.filterNot { it.id == itemId })
            val nextCurrentId = if (_scheduleConfig.value.currentWallpaperId == itemId) {
                remaining.firstOrNull()?.id
            } else {
                _scheduleConfig.value.currentWallpaperId
            }
            syncActiveCollectionItemsLocked(
                updatedItems = remaining,
                updatedCurrentWallpaperId = nextCurrentId
            )
            if (target != null && target.id.startsWith("usr_")) {
                val stillReferenced = _collections.value.any { col ->
                    col.items.any { it.uriString == target.uriString }
                }
                if (!stillReferenced) {
                    deleteOwnedImageFile(target.uriString)
                }
            }
        }
    }

    fun moveItem(itemId: String, direction: Int) {
        if (direction == 0) return
        synchronized(lock) {
            val list = _items.value.toMutableList()
            val idx = list.indexOfFirst { it.id == itemId }
            if (idx == -1) return
            val targetIdx = (idx + direction).coerceIn(0, list.lastIndex)
            if (idx == targetIdx) return
            val item = list.removeAt(idx)
            list.add(targetIdx, item)
            syncActiveCollectionItemsLocked(updatedItems = reindex(list))
        }
    }

    fun updateScheduleConfig(config: RotationScheduleConfig) {
        synchronized(lock) {
            val prev = _scheduleConfig.value
            if (config.shuffleOrder != prev.shuffleOrder) {
                val activeId = config.activeCollectionId
                _collections.value = _collections.value.map { col ->
                    if (col.id == activeId) col.copy(shuffleQueueIds = emptyList()) else col
                }
            }
            _scheduleConfig.value = config
            persistLocked()
        }
    }

    fun selectAndAdvanceNextWallpaper(random: Random = Random.Default): WallpaperItem? {
        synchronized(lock) {
            val config = _scheduleConfig.value
            val activeCol = resolveActiveCollection(_collections.value, config.activeCollectionId)
            val selection = selectNextWallpaperWithQueue(
                currentId = config.currentWallpaperId,
                items = _items.value,
                shuffle = config.shuffleOrder,
                currentShuffleQueueIds = activeCol?.shuffleQueueIds ?: emptyList(),
                random = random
            ) ?: return null

            val targetColId = activeCol?.id ?: config.activeCollectionId
            _collections.value = _collections.value.map { col ->
                if (col.id == targetColId) {
                    col.copy(shuffleQueueIds = selection.remainingShuffleQueueIds)
                } else {
                    col
                }
            }
            persistLocked()
            return selection.item
        }
    }

    fun markWallpaperApplied(itemId: String, timestampMillis: Long = System.currentTimeMillis()) {
        synchronized(lock) {
            val activeId = _scheduleConfig.value.activeCollectionId
            _collections.value = _collections.value.map { col ->
                if (col.id == activeId) {
                    col.copy(
                        currentWallpaperId = itemId,
                        shuffleQueueIds = col.shuffleQueueIds.filterNot { it == itemId }
                    )
                } else {
                    col
                }
            }
            _scheduleConfig.value = _scheduleConfig.value.copy(
                currentWallpaperId = itemId,
                lastUpdatedEpochMillis = timestampMillis
            )
            persistLocked()
        }
    }

    fun updateDetectedDimensions(cover: ScreenDimensions?, main: ScreenDimensions?) {
        synchronized(lock) {
            val cur = _scheduleConfig.value
            val next = cur.copy(
                detectedCoverWidth = cover?.widthPx ?: cur.detectedCoverWidth,
                detectedCoverHeight = cover?.heightPx ?: cur.detectedCoverHeight,
                detectedMainWidth = main?.widthPx ?: cur.detectedMainWidth,
                detectedMainHeight = main?.heightPx ?: cur.detectedMainHeight
            )
            if (next != cur) {
                _scheduleConfig.value = next
                persistLocked()
            }
        }
    }

    fun getActiveOrFirstItem(): WallpaperItem? {
        val currentList = _items.value
        val activeId = _scheduleConfig.value.currentWallpaperId
        return currentList.firstOrNull { it.id == activeId } ?: currentList.firstOrNull()
    }

    fun reloadFromDisk() {
        loadFromDiskOrSeed()
    }

    private fun reindex(list: List<WallpaperItem>): List<WallpaperItem> =
        list.mapIndexed { idx, item -> item.copy(orderIndex = idx) }

    private fun openUriInputStream(uri: Uri): InputStream? {
        runCatching { appContext.contentResolver.openInputStream(uri) }
            .getOrNull()?.let { return it }
        runCatching {
            appContext.contentResolver.openTypedAssetFileDescriptor(uri, "image/*", null)
                ?.createInputStream()
        }.getOrNull()?.let { return it }
        runCatching {
            appContext.contentResolver.openAssetFileDescriptor(uri, "r")
                ?.createInputStream()
        }.getOrNull()?.let { return it }
        runCatching {
            appContext.contentResolver.openFileDescriptor(uri, "r")
                ?.let { ParcelFileDescriptor.AutoCloseInputStream(it) }
        }.getOrNull()?.let { return it }
        return null
    }

    private fun copyAndNormalizeUri(uri: Uri): File? {
        val tempFile = File(userDir, "tmp_${UUID.randomUUID()}.bin")
        return try {
            val stream = openUriInputStream(uri) ?: return null
            stream.use { input ->
                FileOutputStream(tempFile).use { output ->
                    input.copyTo(output)
                }
            }
            if (!tempFile.exists() || tempFile.length() <= 0L) {
                return null
            }

            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(tempFile.absolutePath, boundsOpts)
            if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) {
                return null
            }

            val rotationDegrees = readExifRotationFromFile(tempFile.absolutePath)
            val maxSide = max(boundsOpts.outWidth, boundsOpts.outHeight)
            val isAlreadyCompactJpeg = maxSide <= MAX_IMPORT_DIMENSION &&
                rotationDegrees == 0f &&
                boundsOpts.outMimeType?.equals("image/jpeg", ignoreCase = true) == true

            val outFile = File(userDir, "img_${UUID.randomUUID()}.jpg")
            if (isAlreadyCompactJpeg && tempFile.renameTo(outFile)) {
                return outFile
            }

            var sampleSize = 1
            while (maxSide / sampleSize > MAX_IMPORT_DIMENSION) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = BitmapFactory.decodeFile(tempFile.absolutePath, decodeOpts) ?: return null

            val finalBitmap = if (rotationDegrees != 0f) {
                val matrix = Matrix().apply { postRotate(rotationDegrees) }
                Bitmap.createBitmap(
                    decoded, 0, 0, decoded.width, decoded.height, matrix, true
                ).also {
                    if (it !== decoded) decoded.recycle()
                }
            } else {
                decoded
            }

            try {
                FileOutputStream(outFile).use { fos ->
                    finalBitmap.compress(Bitmap.CompressFormat.JPEG, 92, fos)
                }
            } finally {
                finalBitmap.recycle()
            }
            outFile
        } catch (_: Exception) {
            null
        } finally {
            if (tempFile.exists()) {
                runCatching { tempFile.delete() }
            }
        }
    }

    private fun readExifRotationFromFile(path: String): Float {
        return try {
            val exif = ExifInterface(path)
            when (
                exif.getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            ) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        } catch (_: Exception) {
            0f
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        return try {
            appContext.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (nameIdx >= 0) {
                            cursor.getString(nameIdx)?.substringBeforeLast('.')
                        } else null
                    } else null
                }
        } catch (_: Exception) {
            null
        }
    }

    private fun persistLocked() {
        val root = JSONObject().apply {
            put("collections", JSONArray().apply {
                _collections.value.forEach { put(serializeCollection(it)) }
            })
            put("items", JSONArray().apply {
                _items.value.forEach { put(serializeItem(it)) }
            })
            put("schedule", serializeSchedule(_scheduleConfig.value))
        }
        val tmpFile = File(appContext.filesDir, "$STATE_FILE_NAME.tmp")
        tmpFile.writeText(root.toString(2))
        tmpFile.renameTo(stateFile)
    }

    private fun serializeCollection(col: WallpaperCollection): JSONObject = JSONObject().apply {
        put("id", col.id)
        put("name", col.name)
        put("createdAtEpochMillis", col.createdAtEpochMillis)
        put("connectedFolderUri", col.connectedFolderUri)
        put("connectedFolderName", col.connectedFolderName)
        put("currentWallpaperId", col.currentWallpaperId)
        put("shuffleQueueIds", JSONArray().apply {
            col.shuffleQueueIds.forEach { put(it) }
        })
        put("items", JSONArray().apply {
            col.items.forEach { put(serializeItem(it)) }
        })
    }

    private fun parseCollection(obj: JSONObject, fallbackIdx: Int): WallpaperCollection {
        val itemsArray = obj.optJSONArray("items") ?: JSONArray()
        val parsedItems = buildList {
            for (i in 0 until itemsArray.length()) {
                add(parseItem(itemsArray.getJSONObject(i), i))
            }
        }.sortedBy { it.orderIndex }

        val folderUri = if (obj.isNull("connectedFolderUri")) {
            null
        } else {
            obj.optString("connectedFolderUri").takeIf { it.isNotBlank() }
        }
        val folderName = if (obj.isNull("connectedFolderName")) {
            null
        } else {
            obj.optString("connectedFolderName").takeIf { it.isNotBlank() }
        }
        val currentId = if (obj.isNull("currentWallpaperId")) {
            null
        } else {
            obj.optString("currentWallpaperId").takeIf { it.isNotBlank() }
        }
        val queueArray = obj.optJSONArray("shuffleQueueIds")
        val shuffleQueueIds = if (queueArray != null) {
            buildList {
                for (i in 0 until queueArray.length()) {
                    queueArray.optString(i).takeIf { it.isNotBlank() }?.let(::add)
                }
            }
        } else {
            emptyList()
        }

        return WallpaperCollection(
            id = obj.optString("id").takeIf { it.isNotBlank() } ?: "col_$fallbackIdx",
            name = obj.optString("name", "Collection ${fallbackIdx + 1}"),
            createdAtEpochMillis = obj.optLong("createdAtEpochMillis", System.currentTimeMillis()),
            items = parsedItems,
            connectedFolderUri = folderUri,
            connectedFolderName = folderName,
            currentWallpaperId = currentId ?: parsedItems.firstOrNull()?.id,
            shuffleQueueIds = shuffleQueueIds
        )
    }

    private fun serializeItem(item: WallpaperItem): JSONObject = JSONObject().apply {
        put("id", item.id)
        put("uriString", item.uriString)
        put("title", item.title)
        put("addedAtEpochMillis", item.addedAtEpochMillis)
        put("orderIndex", item.orderIndex)
        put("enabled", item.enabled)
        put("separateFoldAlignments", item.separateFoldAlignments)
        put("coverAlignment", serializeAlignment(item.coverAlignment))
        put("mainAlignment", serializeAlignment(item.mainAlignment))
        put("sourceUri", item.sourceUri)
    }

    private fun parseItem(obj: JSONObject, fallbackIdx: Int): WallpaperItem {
        val sourceUri = if (obj.isNull("sourceUri")) {
            null
        } else {
            obj.optString("sourceUri").takeIf { it.isNotBlank() }
        }
        return WallpaperItem(
            id = obj.getString("id"),
            uriString = obj.getString("uriString"),
            title = obj.optString("title", "Wallpaper ${fallbackIdx + 1}"),
            addedAtEpochMillis = obj.optLong("addedAtEpochMillis", System.currentTimeMillis()),
            orderIndex = obj.optInt("orderIndex", fallbackIdx),
            enabled = obj.optBoolean("enabled", true),
            separateFoldAlignments = obj.optBoolean("separateFoldAlignments", true),
            coverAlignment = obj.optJSONObject("coverAlignment")?.let(::parseAlignment)
                ?: PictureAlignment(),
            mainAlignment = obj.optJSONObject("mainAlignment")?.let(::parseAlignment)
                ?: PictureAlignment(),
            sourceUri = sourceUri
        )
    }

    private fun serializeAlignment(a: PictureAlignment): JSONObject = JSONObject().apply {
        put("horizontalBias", a.horizontalBias.toDouble())
        put("verticalBias", a.verticalBias.toDouble())
        put("zoom", a.zoom.toDouble())
        put("panOffsetX", a.panOffsetX.toDouble())
        put("panOffsetY", a.panOffsetY.toDouble())
        put("scaleMode", a.scaleMode.name)
        put("dimOverlay", a.dimOverlay.toDouble())
    }

    private fun parseAlignment(obj: JSONObject): PictureAlignment {
        val rawMode = obj.optString("scaleMode", ScaleMode.FILL.name)
        val mode = when (rawMode) {
            ScaleMode.FILL.name, "FILL_CROP" -> ScaleMode.FILL
            ScaleMode.CENTER.name, "FIT_BLUR", "FIT_SOLID", "STRETCH" -> ScaleMode.CENTER
            else -> ScaleMode.FILL
        }
        return PictureAlignment(
            horizontalBias = obj.optDouble("horizontalBias", 0.0).toFloat(),
            verticalBias = obj.optDouble("verticalBias", 0.0).toFloat(),
            zoom = obj.optDouble("zoom", 1.0).toFloat(),
            panOffsetX = obj.optDouble("panOffsetX", 0.0).toFloat(),
            panOffsetY = obj.optDouble("panOffsetY", 0.0).toFloat(),
            scaleMode = mode,
            dimOverlay = obj.optDouble("dimOverlay", 0.0).toFloat()
        )
    }

    private fun serializeSchedule(c: RotationScheduleConfig): JSONObject = JSONObject().apply {
        put("isAutoRotateEnabled", c.isAutoRotateEnabled)
        put("cadence", c.cadence.name)
        put("shuffleOrder", c.shuffleOrder)
        put("destination", c.destination.name)
        put("autoSwitchOnFoldChange", c.autoSwitchOnFoldChange)
        put("currentWallpaperId", c.currentWallpaperId)
        put("lastUpdatedEpochMillis", c.lastUpdatedEpochMillis)
        put("connectedFolderUri", c.connectedFolderUri)
        put("connectedFolderName", c.connectedFolderName)
        put("dimensionProfile", c.dimensionProfile.name)
        put("detectedCoverWidth", c.detectedCoverWidth)
        put("detectedCoverHeight", c.detectedCoverHeight)
        put("detectedMainWidth", c.detectedMainWidth)
        put("detectedMainHeight", c.detectedMainHeight)
        put("activeCollectionId", c.activeCollectionId)
        put("checkUpdatesOnLaunch", c.checkUpdatesOnLaunch)
        put("skippedUpdateTag", c.skippedUpdateTag)
        put("rotateOnScreenLock", c.rotateOnScreenLock)
    }

    private fun parseSchedule(obj: JSONObject): RotationScheduleConfig {
        val cadence = runCatching {
            CadenceInterval.valueOf(obj.optString("cadence", CadenceInterval.EVERY_1_HOUR.name))
        }.getOrDefault(CadenceInterval.EVERY_1_HOUR)
        val destination = runCatching {
            WallpaperDestination.valueOf(
                obj.optString("destination", WallpaperDestination.HOME_AND_LOCK.name)
            )
        }.getOrDefault(WallpaperDestination.HOME_AND_LOCK)
        val dimensionProfile = runCatching {
            DeviceDimensionProfile.valueOf(
                obj.optString("dimensionProfile", DeviceDimensionProfile.AUTO_DETECT.name)
            )
        }.getOrDefault(DeviceDimensionProfile.AUTO_DETECT)
        val currentId = if (obj.isNull("currentWallpaperId")) {
            null
        } else {
            obj.optString("currentWallpaperId").takeIf { it.isNotBlank() }
        }
        val lastUpdated = if (obj.isNull("lastUpdatedEpochMillis")) {
            null
        } else {
            obj.optLong("lastUpdatedEpochMillis")
        }
        val folderUri = if (obj.isNull("connectedFolderUri")) {
            null
        } else {
            obj.optString("connectedFolderUri").takeIf { it.isNotBlank() }
        }
        val folderName = if (obj.isNull("connectedFolderName")) {
            null
        } else {
            obj.optString("connectedFolderName").takeIf { it.isNotBlank() }
        }
        val coverW = if (obj.isNull("detectedCoverWidth")) null else obj.optInt("detectedCoverWidth")
        val coverH = if (obj.isNull("detectedCoverHeight")) null else obj.optInt("detectedCoverHeight")
        val mainW = if (obj.isNull("detectedMainWidth")) null else obj.optInt("detectedMainWidth")
        val mainH = if (obj.isNull("detectedMainHeight")) null else obj.optInt("detectedMainHeight")
        val activeColId = obj.optString("activeCollectionId", DEFAULT_COLLECTION_ID)
            .takeIf { it.isNotBlank() } ?: DEFAULT_COLLECTION_ID
        val skippedUpdateTag = if (obj.isNull("skippedUpdateTag")) {
            null
        } else {
            obj.optString("skippedUpdateTag").takeIf { it.isNotBlank() }
        }
        return RotationScheduleConfig(
            isAutoRotateEnabled = obj.optBoolean("isAutoRotateEnabled", false),
            cadence = cadence,
            shuffleOrder = obj.optBoolean("shuffleOrder", false),
            destination = destination,
            autoSwitchOnFoldChange = obj.optBoolean("autoSwitchOnFoldChange", true),
            currentWallpaperId = currentId,
            lastUpdatedEpochMillis = lastUpdated,
            connectedFolderUri = folderUri,
            connectedFolderName = folderName,
            dimensionProfile = dimensionProfile,
            detectedCoverWidth = coverW?.takeIf { it > 0 },
            detectedCoverHeight = coverH?.takeIf { it > 0 },
            detectedMainWidth = mainW?.takeIf { it > 0 },
            detectedMainHeight = mainH?.takeIf { it > 0 },
            activeCollectionId = activeColId,
            checkUpdatesOnLaunch = obj.optBoolean("checkUpdatesOnLaunch", true),
            skippedUpdateTag = skippedUpdateTag,
            rotateOnScreenLock = obj.optBoolean("rotateOnScreenLock", false)
        )
    }

    companion object {
        private const val STATE_FILE_NAME = "fold_wallpaper_state.json"
        private const val USER_WALLPAPERS_DIR = "user_wallpapers"
        private const val MAX_IMPORT_DIMENSION = 4096
        private const val MAX_FOLDER_DEPTH = 2
        private val IMAGE_EXTENSIONS = setOf(
            "jpg", "jpeg", "png", "webp", "bmp", "heic", "heif", "avif"
        )

        fun resolveActiveCollection(
            collections: List<WallpaperCollection>,
            activeCollectionId: String
        ): WallpaperCollection? {
            if (collections.isEmpty()) return null
            return collections.firstOrNull { it.id == activeCollectionId } ?: collections.first()
        }

        fun isImageDocument(
            mimeType: String?,
            displayName: String?,
            documentId: String? = null
        ): Boolean {
            if (mimeType?.startsWith("image/", ignoreCase = true) == true) {
                return true
            }
            return hasImageExtension(displayName) || hasImageExtension(documentId)
        }

        private fun hasImageExtension(name: String?): Boolean {
            val fileName = name?.substringAfterLast('/') ?: return false
            val ext = fileName
                .takeIf { '.' in it }
                ?.substringAfterLast('.')
                ?.lowercase(Locale.US)
                ?: return false
            return ext in IMAGE_EXTENSIONS
        }

        @Volatile
        private var instance: WallpaperRepository? = null

        fun getInstance(context: Context): WallpaperRepository {
            return instance ?: synchronized(this) {
                instance ?: WallpaperRepository(context).also { instance = it }
            }
        }

        fun buildShuffledCycleIds(
            enabledItems: List<WallpaperItem>,
            currentId: String?,
            random: Random = Random.Default
        ): List<String> {
            if (enabledItems.isEmpty()) return emptyList()
            if (enabledItems.size == 1) return listOf(enabledItems.first().id)

            val hasCurrent = currentId != null && enabledItems.any { it.id == currentId }
            if (!hasCurrent) {
                return enabledItems.shuffled(random).map { it.id }
            }

            val othersShuffled = enabledItems
                .filter { it.id != currentId }
                .shuffled(random)
                .mapTo(mutableListOf()) { it.id }
            val totalSize = enabledItems.size
            val minSecondHalfIdx = (totalSize / 2).coerceAtLeast(1)
            val insertIdx = if (minSecondHalfIdx < totalSize) {
                random.nextInt(minSecondHalfIdx, totalSize)
            } else {
                othersShuffled.size
            }
            othersShuffled.add(insertIdx, currentId)
            return othersShuffled
        }

        fun selectNextWallpaperWithQueue(
            currentId: String?,
            items: List<WallpaperItem>,
            shuffle: Boolean,
            currentShuffleQueueIds: List<String> = emptyList(),
            random: Random = Random.Default
        ): NextWallpaperSelection? {
            val enabledItems = items.filter { it.enabled }.sortedBy { it.orderIndex }
            if (enabledItems.isEmpty()) return null

            if (!shuffle) {
                if (enabledItems.size == 1) {
                    return NextWallpaperSelection(
                        item = enabledItems.first(),
                        remainingShuffleQueueIds = emptyList()
                    )
                }
                val currentIndex = enabledItems.indexOfFirst { it.id == currentId }
                val nextItem = if (currentIndex == -1) {
                    enabledItems.first()
                } else {
                    enabledItems[(currentIndex + 1) % enabledItems.size]
                }
                return NextWallpaperSelection(
                    item = nextItem,
                    remainingShuffleQueueIds = emptyList()
                )
            }

            val enabledById = enabledItems.associateBy { it.id }
            var filteredQueue = currentShuffleQueueIds
                .distinct()
                .filter { it in enabledById }
            if (filteredQueue.firstOrNull() == currentId && enabledItems.size > 1) {
                filteredQueue = filteredQueue.drop(1)
            }

            val activeQueue = filteredQueue.ifEmpty {
                buildShuffledCycleIds(enabledItems, currentId, random)
            }
            val nextId = activeQueue.firstOrNull() ?: return null
            val nextItem = enabledById[nextId] ?: enabledItems.first()
            return NextWallpaperSelection(
                item = nextItem,
                remainingShuffleQueueIds = activeQueue.drop(1)
            )
        }

        fun selectNextWallpaper(
            currentId: String?,
            items: List<WallpaperItem>,
            shuffle: Boolean,
            random: Random = Random.Default
        ): WallpaperItem? = selectNextWallpaperWithQueue(
            currentId = currentId,
            items = items,
            shuffle = shuffle,
            currentShuffleQueueIds = emptyList(),
            random = random
        )?.item

        fun loadBitmapFromUri(
            context: Context,
            uriString: String,
            maxDimension: Int = 2560
        ): Bitmap? {
            return try {
                val uri = Uri.parse(uriString)
                val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                if (uri.scheme == "file") {
                    val path = uri.path ?: return null
                    BitmapFactory.decodeFile(path, boundsOpts)
                    if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return null
                    var sample = 1
                    val maxSide = max(boundsOpts.outWidth, boundsOpts.outHeight)
                    while (maxSide / sample > maxDimension) sample *= 2
                    BitmapFactory.decodeFile(
                        path,
                        BitmapFactory.Options().apply { inSampleSize = sample }
                    )
                } else {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream, null, boundsOpts)
                    }
                    if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return null
                    var sample = 1
                    val maxSide = max(boundsOpts.outWidth, boundsOpts.outHeight)
                    while (maxSide / sample > maxDimension) sample *= 2
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(
                            stream,
                            null,
                            BitmapFactory.Options().apply { inSampleSize = sample }
                        )
                    }
                }
            } catch (_: Exception) {
                null
            }
        }
    }
}
