package fr.clairaudio.player

import android.app.PendingIntent
import android.content.Intent
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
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
 private val rootId = "root"
 private var catalog: List<MediaItem> = emptyList()
 override fun onCreate() {
  super.onCreate()
  catalog = Library.songs(this)
  player = ExoPlayer.Builder(this).build().apply { setAudioAttributes(androidx.media3.common.AudioAttributes.DEFAULT, true); setMediaItems(catalog); prepare() }
  session = MediaLibrarySession.Builder(this,player,object : MediaLibrarySession.Callback {
   override fun onGetLibraryRoot(session: MediaLibrarySession, browser: MediaSession.ControllerInfo, params: LibraryParams?): ListenableFuture<LibraryResult<MediaItem>> = Futures.immediateFuture(LibraryResult.ofItem(folder(rootId,"Musique"),params))
   override fun onGetChildren(session: MediaLibrarySession, browser: MediaSession.ControllerInfo, parentId: String, page: Int, pageSize: Int, params: LibraryParams?): ListenableFuture<LibraryResult<com.google.common.collect.ImmutableList<MediaItem>>> {
    if(parentId != rootId) return Futures.immediateFuture(LibraryResult.ofError(SessionError.ERROR_BAD_VALUE))
    val start = (page.toLong()*pageSize).coerceAtMost(catalog.size.toLong()).toInt()
    val end = (start.toLong()+pageSize).coerceAtMost(catalog.size.toLong()).toInt()
    return Futures.immediateFuture(LibraryResult.ofItemList(catalog.subList(start,end),params))
   }
   override fun onGetItem(session: MediaLibrarySession, browser: MediaSession.ControllerInfo, mediaId: String): ListenableFuture<LibraryResult<MediaItem>> = Futures.immediateFuture(catalog.find { it.mediaId == mediaId }?.let { LibraryResult.ofItem(it,null) } ?: LibraryResult.ofError(SessionError.ERROR_BAD_VALUE))
   override fun onAddMediaItems(session: MediaSession, controller: MediaSession.ControllerInfo, mediaItems: List<MediaItem>): ListenableFuture<List<MediaItem>> = Futures.immediateFuture(mediaItems.mapNotNull { item -> catalog.find { it.mediaId == item.mediaId } })
  }).setSessionActivity(PendingIntent.getActivity(this,0,Intent(this,MainActivity::class.java),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)).build()
 }
 private fun folder(id:String,title:String)=MediaItem.Builder().setMediaId(id).setMediaMetadata(androidx.media3.common.MediaMetadata.Builder().setTitle(title).setIsBrowsable(true).setIsPlayable(false).build()).build()
 override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession = session
 override fun onDestroy() { session.release(); player.release(); super.onDestroy() }
}