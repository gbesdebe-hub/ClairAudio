package fr.clairaudio.player

import android.Manifest
import android.app.Activity
import android.content.ComponentName
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.documentfile.provider.DocumentFile
import android.view.Gravity
import android.view.ViewGroup
import android.widget.*
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.MoreExecutors

class MainActivity : Activity() {
 private var controller: MediaController? = null
 private lateinit var status: TextView
 private lateinit var list: LinearLayout
 private var songs = emptyList<androidx.media3.common.MediaItem>()
 private var entries = emptyList<AudioEntry>()
 private var sortByAdded = false
 private val chooseFolderRequest = 202
 private var podcastFolder: Uri? = null
 override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState)
  val screen=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(20,20,20,12) }
  val title=TextView(this).apply { text="ClairAudio"; textSize=26f; gravity=Gravity.CENTER }
  screen.addView(title)
  status=TextView(this).apply { text="Bibliothèque locale, sans pochettes"; textSize=15f }
  screen.addView(status)
  val controls=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL }
  fun button(label:String, action:()->Unit) { controls.addView(Button(this).apply { text=label; setOnClickListener { action() } },LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1f)) }
  button("◀◀") { controller?.seekToPreviousMediaItem() }
  button("▶ / ❚❚") { controller?.let { if(it.isPlaying) it.pause() else it.play() } }
  button("▶▶") { controller?.seekToNextMediaItem() }
  screen.addView(controls)
  podcastFolder = getPreferences(MODE_PRIVATE).getString("podcastFolder",null)?.let(Uri::parse)
  val folderButton=Button(this).apply { text="Dossier podcasts : choisir / modifier"; setOnClickListener { choosePodcastFolder() } }
  screen.addView(folderButton)
  val scan=Button(this).apply { text="Actualiser la bibliothèque"; setOnClickListener { loadSongs() } }
  val sort=Button(this).apply { text="Tri : modification récente"; setOnClickListener { sortByAdded = !sortByAdded; text=if(sortByAdded) "Tri : ajout récent" else "Tri : modification récente"; renderSongs() } }
  screen.addView(sort)
  if(intent?.action == android.content.Intent.ACTION_SEND) showSharedLink(intent)
  screen.addView(scan)
  val scroll=ScrollView(this); list=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }; scroll.addView(list); screen.addView(scroll,LinearLayout.LayoutParams(-1,0,1f)); setContentView(screen)
  val permission=if(Build.VERSION.SDK_INT>=33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE
  if(ContextCompat.checkSelfPermission(this,permission)!=PackageManager.PERMISSION_GRANTED) ActivityCompat.requestPermissions(this,arrayOf(permission),1) else connect()
 }
 private fun connect() {
  val token=SessionToken(this,ComponentName(this,MusicService::class.java))
  val future=MediaController.Builder(this,token).buildAsync()
  future.addListener({ try { controller=future.get(); loadSongs() } catch(e:Exception) { status.text="Connexion audio impossible : ${e.message}" } },MoreExecutors.directExecutor())
 }
 private fun choosePodcastFolder() {
  val picker=Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
   addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
   podcastFolder?.let { putExtra(DocumentsContract.EXTRA_INITIAL_URI,it) }
  }
  startActivityForResult(picker,chooseFolderRequest)
 }
 override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?) {
  super.onActivityResult(requestCode,resultCode,data)
  if(requestCode!=chooseFolderRequest || resultCode!=RESULT_OK) return
  val uri=data?.data ?: return
  try {
   val flags=data.flags and (Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
   contentResolver.takePersistableUriPermission(uri,flags)
   podcastFolder=uri
   getPreferences(MODE_PRIVATE).edit().putString("podcastFolder",uri.toString()).apply()
   status.text="Dossier podcasts enregistré : ${DocumentFile.fromTreeUri(this,uri)?.name ?: uri}"
  } catch(e:SecurityException) { status.text="Autorisation dossier refusée : ${e.message}" }
 }
 private fun loadSongs() {
  entries = Library.entries(this)
  renderSongs()
 }
 private fun renderSongs() {
  list.removeAllViews()
  status.text="${entries.size} fichiers audio, podcasts inclus"
  val sorted = entries.groupBy { it.folder }.toSortedMap(String.CASE_INSENSITIVE_ORDER)
  songs = sorted.values.flatMap { group -> if(sortByAdded) group.sortedByDescending { it.added } else group.sortedByDescending { it.modified } }.map { it.item }
  sorted.forEach { (folder,group) ->
   val heading=TextView(this).apply { text="📁 $folder (${group.size})"; textSize=18f; setPadding(0,16,0,8) }
   list.addView(heading)
   val ordered=if(sortByAdded) group.sortedByDescending { it.added } else group.sortedByDescending { it.modified }
   ordered.forEach { entry ->
    val song=entry.item
    val row=Button(this).apply { isAllCaps=false; gravity=Gravity.START or Gravity.CENTER_VERTICAL; text="${song.mediaMetadata.title}  •  ${song.mediaMetadata.artist}"; setOnClickListener {
     val index=songs.indexOfFirst { it.mediaId==song.mediaId }
     if(index>=0) controller?.apply { setMediaItems(songs,index,0); prepare(); play() }
     status.text="Lecture : ${song.mediaMetadata.title}"
    } }
    list.addView(row,LinearLayout.LayoutParams(-1,ViewGroup.LayoutParams.WRAP_CONTENT))
   }
  }
 }
 private fun showSharedLink(shared:android.content.Intent) {
  val text=shared.getStringExtra(android.content.Intent.EXTRA_TEXT) ?: return
  android.app.AlertDialog.Builder(this).setTitle("Lien reçu").setMessage("ClairAudio peut recevoir ce lien, mais ne télécharge pas automatiquement les flux YouTube. Pour un MP3 autorisé, téléchargez le fichier depuis sa source, puis placez-le sur la carte SD.\n\n$text").setPositiveButton("OK",null).show()
 }
 override fun onNewIntent(intent:android.content.Intent) { super.onNewIntent(intent); setIntent(intent); if(intent.action==android.content.Intent.ACTION_SEND) showSharedLink(intent) }
 override fun onRequestPermissionsResult(requestCode:Int,permissions:Array<out String>,grantResults:IntArray) { super.onRequestPermissionsResult(requestCode,permissions,grantResults); if(requestCode==1 && grantResults.firstOrNull()==PackageManager.PERMISSION_GRANTED) connect() else status.text="Autorisez l'accès aux fichiers audio dans les paramètres." }
 override fun onDestroy() { controller?.release(); super.onDestroy() }
}