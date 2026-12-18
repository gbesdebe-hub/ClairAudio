package fr.clairaudio.player

import android.content.ContentUris
import android.content.Context
import android.provider.MediaStore
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata

data class AudioEntry(val item: MediaItem, val folder: String, val modified: Long, val added: Long, val isPodcast: Boolean, val volume: String = "Mémoire")

object Library {
 private val extensions = listOf("mp3", "flac", "aac", "m4a", "ogg", "opus", "wav", "wma")
 fun isAudio(name: String): Boolean = extensions.any { name.endsWith(".$it", ignoreCase = true) }
 fun entries(context: Context): List<AudioEntry> {
  val collection = MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
  val projection = arrayOf(MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE, MediaStore.Audio.Media.ARTIST, MediaStore.Audio.Media.ALBUM, MediaStore.Audio.Media.DURATION, MediaStore.Audio.Media.DATE_MODIFIED, MediaStore.Audio.Media.DATE_ADDED, MediaStore.Audio.Media.RELATIVE_PATH, MediaStore.Audio.Media.IS_PODCAST, MediaStore.Audio.Media.DISPLAY_NAME, MediaStore.Audio.Media.VOLUME_NAME)
  val result = mutableListOf<AudioEntry>()
  context.contentResolver.query(collection, projection, null, null, null)?.use { c ->
   fun index(key: String) = c.getColumnIndexOrThrow(key)
   while (c.moveToNext()) {
    val name = c.getString(index(MediaStore.Audio.Media.DISPLAY_NAME)) ?: continue
    if (!isAudio(name)) continue
    val id = c.getLong(index(MediaStore.Audio.Media._ID))
    val volume = c.getString(index(MediaStore.Audio.Media.VOLUME_NAME)) ?: "external_primary"
    val uri = ContentUris.withAppendedId(MediaStore.Audio.Media.getContentUri(volume), id)
    val folder = c.getString(index(MediaStore.Audio.Media.RELATIVE_PATH)) ?: "Autres/"
    val item = MediaItem.Builder().setMediaId(uri.toString()).setUri(uri).setMediaMetadata(MediaMetadata.Builder()
     .setTitle(c.getString(index(MediaStore.Audio.Media.TITLE)) ?: name)
     .setArtist(c.getString(index(MediaStore.Audio.Media.ARTIST)) ?: "Artiste inconnu")
     .setAlbumTitle(c.getString(index(MediaStore.Audio.Media.ALBUM)) ?: "Album inconnu")
     .setDurationMs(c.getLong(index(MediaStore.Audio.Media.DURATION))).setIsPlayable(true).build()).build()
    result.add(AudioEntry(item, folder, c.getLong(index(MediaStore.Audio.Media.DATE_MODIFIED)), c.getLong(index(MediaStore.Audio.Media.DATE_ADDED)), c.getInt(index(MediaStore.Audio.Media.IS_PODCAST)) == 1 || folder.contains("podcast", true), if (volume == "external_primary") "Mémoire interne" else "Carte SD ($volume)"))
   }
  }
  return result.sortedBy { (it.item.mediaMetadata.title ?: "").toString().lowercase() }
 }
 fun songs(context: Context): List<MediaItem> = entries(context).map { it.item }
}
