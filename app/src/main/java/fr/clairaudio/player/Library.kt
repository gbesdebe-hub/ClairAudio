package fr.clairaudio.player

import android.content.ContentUris
import android.content.Context
import android.provider.MediaStore
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata

data class AudioEntry(val item: MediaItem, val folder: String, val modified: Long, val added: Long, val isPodcast: Boolean)

object Library {
 fun entries(context: Context): List<AudioEntry> {
  val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
  val projection = arrayOf(MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE, MediaStore.Audio.Media.ARTIST, MediaStore.Audio.Media.ALBUM, MediaStore.Audio.Media.DURATION, MediaStore.Audio.Media.DATE_MODIFIED, MediaStore.Audio.Media.DATE_ADDED, MediaStore.Audio.Media.RELATIVE_PATH, MediaStore.Audio.Media.IS_PODCAST, MediaStore.Audio.Media.DISPLAY_NAME)
  val result = mutableListOf<AudioEntry>()
  context.contentResolver.query(collection, projection, null, null, null)?.use { c ->
   fun col(s: String) = c.getColumnIndexOrThrow(s)
   while(c.moveToNext()) {
    val id = c.getLong(col(MediaStore.Audio.Media._ID))
    val folder = c.getString(col(MediaStore.Audio.Media.RELATIVE_PATH)) ?: "Dossier inconnu/"
    val filename = c.getString(col(MediaStore.Audio.Media.DISPLAY_NAME)) ?: ""
    if (!filename.lowercase().endsWithAny(".mp3", ".flac", ".aac", ".m4a", ".ogg", ".opus", ".wav", ".wma")) continue
    val uri = ContentUris.withAppendedId(collection,id)
    val meta = MediaMetadata.Builder().setTitle(c.getString(col(MediaStore.Audio.Media.TITLE)) ?: filename).setArtist(c.getString(col(MediaStore.Audio.Media.ARTIST)) ?: "Artiste inconnu").setAlbumTitle(c.getString(col(MediaStore.Audio.Media.ALBUM)) ?: "Album inconnu").setDurationMs(c.getLong(col(MediaStore.Audio.Media.DURATION))).setIsPlayable(true).build()
    val item = MediaItem.Builder().setMediaId(uri.toString()).setUri(uri).setMediaMetadata(meta).build()
    result.add(AudioEntry(item,folder,c.getLong(col(MediaStore.Audio.Media.DATE_MODIFIED)),c.getLong(col(MediaStore.Audio.Media.DATE_ADDED)),c.getInt(col(MediaStore.Audio.Media.IS_PODCAST)) == 1 || folder.contains("podcast",true)))
   }
  }
  return result.sortedWith(compareBy<AudioEntry> { it.folder.lowercase() }.thenByDescending { it.modified }.thenByDescending { it.added })
 }
 private fun String.endsWithAny(vararg suffixes:String)=suffixes.any { endsWith(it) }
 fun songs(context: Context): List<MediaItem> = entries(context).map { it.item }
}
