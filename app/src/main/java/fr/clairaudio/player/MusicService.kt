package fr.clairaudio.player

import android.app.PendingIntent
import android.content.Intent
import android.os.Handler
import android.os.Looper
import org.json.JSONArray
import org.json.JSONObject
import androidx.media3.common.Player
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionError
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture

class MusicService : MediaLibraryService() {
 private lateinit var player: ExoPlayer
 private lateinit var session: MediaLibrarySession
 private var catalog: List<MediaItem> = emptyList()
 private var initializing = true
 private val saveHandler = Handler(Looper.getMainLooper())
 private val store by lazy { getSharedPreferences("playback_resume", MODE_PRIVATE) }
 private val periodicSave = object : Runnable {
  override fun run() { if(::player.isInitialized) savePlayback(); saveHandler.postDelayed(this, 5000) }
 }
 private fun savePlayback() {
  if(initializing || !::player.isInitialized || player.mediaItemCount == 0) return
  val queue = JSONArray()
  for(i in 0 until player.mediaItemCount) {
   val item = player.getMediaItemAt(i)
   val uri = item.localConfiguration?.uri ?: continue
   queue.put(JSONObject().put("id",item.mediaId).put("uri",uri.toString())
    .put("title",item.mediaMetadata.title?.toString() ?: "Audio")
    .put("artist",item.mediaMetadata.artist?.toString() ?: ""))
  }
  store.edit().putString("queue",queue.toString())
   .putInt("index",player.currentMediaItemIndex.coerceAtLeast(0))
   .putLong("position",player.currentPosition.coerceAtLeast(0L))
   .putBoolean("shuffle",player.shuffleModeEnabled)
   .putInt("repeat",player.repeatMode).apply()
 }
 private fun restorePlayback(): Boolean {
  val text = store.getString("queue",null) ?: return false
  return try {
   val array=JSONArray(text)
   val restored=mutableListOf<MediaItem>()
   for(i in 0 until array.length()) {
    val data=array.getJSONObject(i)
    val uri=android.net.Uri.parse(data.getString("uri"))
    if(uri.scheme != "content") continue
    restored.add(MediaItem.Builder().setMediaId(data.optString("id",uri.toString()))
     .setUri(uri).setMediaMetadata(MediaMetadata.Builder()
      .setTitle(data.optString("title","Audio"))
      .setArtist(data.optString("artist",""))
      .setIsPlayable(true).build()).build())
   }
   if(restored.isEmpty()) false else {
    player.setMediaItems(restored,store.getInt("index",0).coerceIn(0,restored.lastIndex),store.getLong("position",0).coerceAtLeast(0L))
    player.shuffleModeEnabled=store.getBoolean("shuffle",false)
    player.repeatMode=store.getInt("repeat",Player.REPEAT_MODE_OFF)
    player.prepare()
    // Never start automatically after process or device restart.
    true
   }
  } catch(e:Exception) { android.util.Log.w("ClairAudio","Impossible de restaurer la lecture",e); false }
 }

 override fun onCreate() {
  super.onCreate()
  catalog = Library.songs(this)
  player = ExoPlayer.Builder(this).build().apply {
   setAudioAttributes(androidx.media3.common.AudioAttributes.DEFAULT, true)
   addListener(object : Player.Listener {
    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) { savePlayback() }
    override fun onIsPlayingChanged(isPlaying: Boolean) { savePlayback() }
    override fun onPlaybackStateChanged(playbackState: Int) { savePlayback() }
   })
  }
  if(!restorePlayback()) player.apply { setMediaItems(catalog); prepare() }
  initializing = false
  saveHandler.postDelayed(periodicSave,5000)
  session = MediaLibrarySession.Builder(this, player, object : MediaLibrarySession.Callback {
   override fun onGetLibraryRoot(session: MediaLibrarySession, browser: MediaSession.ControllerInfo, params: LibraryParams?): ListenableFuture<LibraryResult<MediaItem>> = Futures.immediateFuture(LibraryResult.ofItem(MediaItem.Builder().setMediaId("root").setMediaMetadata(MediaMetadata.Builder().setTitle("ClairAudio").setIsBrowsable(true).setIsPlayable(false).build()).build(), params))
   override fun onGetChildren(session: MediaLibrarySession, browser: MediaSession.ControllerInfo, parentId: String, page: Int, pageSize: Int, params: LibraryParams?): ListenableFuture<LibraryResult<com.google.common.collect.ImmutableList<MediaItem>>> {
    if(parentId != "root" || page < 0 || pageSize <= 0) return Futures.immediateFuture(LibraryResult.ofError(SessionError.ERROR_BAD_VALUE))
    val start = (page.toLong() * pageSize).coerceAtMost(catalog.size.toLong()).toInt()
    val end = (start.toLong() + pageSize).coerceAtMost(catalog.size.toLong()).toInt()
    return Futures.immediateFuture(LibraryResult.ofItemList(catalog.subList(start, end), params))
   }
   override fun onGetItem(session: MediaLibrarySession, browser: MediaSession.ControllerInfo, mediaId: String): ListenableFuture<LibraryResult<MediaItem>> = Futures.immediateFuture(catalog.find { it.mediaId == mediaId }?.let { LibraryResult.ofItem(it, null) } ?: LibraryResult.ofError(SessionError.ERROR_BAD_VALUE))
   override fun onAddMediaItems(session: MediaSession, controller: MediaSession.ControllerInfo, mediaItems: List<MediaItem>): ListenableFuture<List<MediaItem>> = Futures.immediateFuture(mediaItems.mapNotNull { requested ->
    catalog.find { it.mediaId == requested.mediaId } ?: requested.takeIf { it.localConfiguration?.uri?.scheme == "content" }
   })
  }).setSessionActivity(PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)).build()
 }
 override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession = session
 override fun onDestroy() { saveHandler.removeCallbacks(periodicSave); savePlayback(); session.release(); player.release(); super.onDestroy() }
}
