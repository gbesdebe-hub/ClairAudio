package fr.clairaudio.player

import android.Manifest
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.DocumentsContract
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.content.res.ColorStateList
import android.util.TypedValue
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.documentfile.provider.DocumentFile
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.android.material.button.MaterialButton
import com.google.android.material.tabs.TabLayout
import com.google.common.util.concurrent.MoreExecutors

class MainActivity : AppCompatActivity() {
 private var controller: MediaController? = null
 private lateinit var status: TextView
 private lateinit var list: GridView
 private lateinit var tabs: TabLayout
 private lateinit var playButton: MaterialButton
 private lateinit var shuffleButton: MaterialButton
 private var entries: List<AudioEntry> = emptyList()
 private var tab = 0
 private var currentFolder: DocumentFile? = null
 private val folderHistory = mutableListOf<DocumentFile>()
 private var gridMode = false
 private lateinit var viewButton: MaterialButton
 private var selectedTree: Uri? = null
 private var podcastFolder: Uri? = null
 private var shuffle = false
 private var sortMode = 0
 private var palette = 0
 private var backgroundChoice = 0
 private var backgroundOpacity = 0
 private var compact = false
 private var showArtist = true
 private lateinit var rootLayout: LinearLayout
 private lateinit var headingView: TextView
 private lateinit var toolbar: LinearLayout
 private lateinit var playerBar: LinearLayout
 private lateinit var settingsButton: MaterialButton
 private lateinit var miniTitle: TextView
 private lateinit var miniArtist: TextView
 private lateinit var miniProgress: SeekBar
 private lateinit var elapsedLabel: TextView
 private lateinit var durationLabel: TextView
 private var draggingSeek = false
 private fun formatTime(ms: Long): String {
  val seconds = (ms.coerceAtLeast(0L) / 1000)
  return if(seconds >= 3600) "%d:%02d:%02d".format(seconds/3600,(seconds%3600)/60,seconds%60)
   else "%d:%02d".format(seconds/60,seconds%60)
 }
 private val uiHandler = Handler(Looper.getMainLooper())
 private val updateMini = object : Runnable {
  override fun run() {
   if(::miniTitle.isInitialized) {
    val item=controller?.currentMediaItem
    miniTitle.text=item?.mediaMetadata?.title ?: "Aucune lecture"
    miniArtist.text=item?.mediaMetadata?.artist ?: "Choisissez un titre"
    val duration=controller?.duration ?: 0L
    val pos=controller?.currentPosition ?: 0L
    val validDuration = duration > 0 && duration != androidx.media3.common.C.TIME_UNSET
    if(!draggingSeek) {
     miniProgress.isEnabled = validDuration
     miniProgress.progress = if(validDuration) ((pos.coerceAtLeast(0L)*1000)/duration).toInt().coerceIn(0,1000) else 0
     elapsedLabel.text = formatTime(pos)
    }
    durationLabel.text = if(validDuration) formatTime(duration) else "--:--"
    playButton.text=if(controller?.isPlaying==true) "Ⅱ" else "▶"
   }
   uiHandler.postDelayed(this,750)
  }
 }
 private lateinit var sortButton: MaterialButton
 private val requestTree = 202
 private val requestPodcast = 203
 private val prefs by lazy { getSharedPreferences("clairaudio", MODE_PRIVATE) }
 private var visibleItems: List<Pair<String, () -> Unit>> = emptyList()

 override fun onCreate(savedInstanceState: Bundle?) {
  super.onCreate(savedInstanceState)
  palette = prefs.getInt("palette",0)
  backgroundChoice = prefs.getInt("backgroundChoice",0).coerceIn(0,9)
  backgroundOpacity = prefs.getInt("backgroundOpacity",0).coerceIn(0,100)
  compact = prefs.getBoolean("compact",false)
  showArtist = prefs.getBoolean("showArtist",true)
  gridMode = prefs.getBoolean("gridMode",false)
  sortMode = prefs.getInt("sortMode",0).coerceIn(0,2)
  shuffle = prefs.getBoolean("shuffle",false)
  val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, 0, 0, 0); setBackgroundColor(Color.rgb(250,250,252)) }
  rootLayout = root
  root.setOnApplyWindowInsetsListener { view, insets ->
   val bars = insets.getInsets(WindowInsets.Type.systemBars())
   view.setPadding(0, bars.top, 0, bars.bottom)
   insets
  }
  val heading = TextView(this).apply { text = "ClairAudio"; textSize = 23f; setTextColor(Color.rgb(26,27,31)); setTypeface(null, Typeface.BOLD); setPadding(22, 20, 18, 14) }
  headingView = heading
  val top = LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL; gravity=Gravity.CENTER_VERTICAL }
  top.addView(heading,LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1f))
  root.addView(top)
  tabs = TabLayout(this).apply {
   addTab(newTab().setText("Titres")); addTab(newTab().setText("Artistes")); addTab(newTab().setText("Dossiers"))
   addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
    override fun onTabSelected(t: TabLayout.Tab) { tab = t.position; render() }
    override fun onTabUnselected(t: TabLayout.Tab) {}
    override fun onTabReselected(t: TabLayout.Tab) { tab = t.position; render() }
   })
  }
  root.addView(tabs)
  status = TextView(this).apply { text = "Chargement de la bibliothèque…"; setTextColor(Color.rgb(65,67,75)); setPadding(8, 8, 8, 8) }
  root.addView(status)
  toolbar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
  fun tool(text: String, action: () -> Unit): MaterialButton = MaterialButton(this).apply {
   this.text = text; isAllCaps = false; setOnClickListener { action() }
   toolbar.addView(this, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
  }
  tool("Actualiser") { loadSongs() }
  shuffleButton = tool("Aléatoire : non") { shuffle = !shuffle; prefs.edit().putBoolean("shuffle",shuffle).apply(); controller?.shuffleModeEnabled = shuffle; shuffleButton.text = if(shuffle) "Aléatoire : oui" else "Aléatoire : non" }
  settingsButton = MaterialButton(this).apply { text = "⚙"; contentDescription="Paramètres"; isAllCaps = false; setOnClickListener { showSettings() }; minWidth=48 }
  top.addView(settingsButton)
  // Compact library actions below tabs
  root.addView(toolbar)
  shuffleButton.text = if(shuffle) "Aléatoire : oui" else "Aléatoire : non"
  sortButton = MaterialButton(this).apply { text = "Tri : titre A–Z"; isAllCaps = false; setOnClickListener {
   sortMode = (sortMode + 1) % 3
   text = when(sortMode) { 1 -> "Tri : ajout récent d’abord"; 2 -> "Tri : modification récente d’abord"; else -> "Tri : titre A–Z" }
   prefs.edit().putInt("sortMode",sortMode).apply()
   render()
  } }
  sortButton.text = sortLabel()
  root.addView(sortButton)
  viewButton = MaterialButton(this).apply { text = "Affichage : liste"; isAllCaps = false; setOnClickListener {
   gridMode = !gridMode; text = if(gridMode) "Affichage : icônes" else "Affichage : liste"
   list.numColumns = if(gridMode) 2 else 1
   list.verticalSpacing = if(gridMode) 10 else 2
   list.horizontalSpacing = if(gridMode) 10 else 0
   prefs.edit().putBoolean("gridMode",gridMode).apply()
   if(tab == 2) renderFolders() else render()
  } }
  viewButton.text = if(gridMode) "Affichage : icônes" else "Affichage : liste"
  root.addView(viewButton)
  list = GridView(this).apply { numColumns = if(gridMode) 2 else 1; verticalSpacing = 1; setBackgroundColor(Color.WHITE); setOnItemClickListener { _, _, pos, _ -> visibleItems.getOrNull(pos)?.second?.invoke() } }
  root.addView(list, LinearLayout.LayoutParams(-1, 0, 1f))
  playerBar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
  fun playback(text: String, action: () -> Unit): MaterialButton = MaterialButton(this).apply {
   this.text = text; setOnClickListener { action() }; playerBar.addView(this, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
  }
  playback("◀◀") { controller?.seekToPreviousMediaItem() }
  playButton = playback("▶ / ❚❚") { controller?.let { if(it.isPlaying) it.pause() else it.play() } }
  playback("▶▶") { controller?.seekToNextMediaItem() }
  val mini = LinearLayout(this).apply {
   orientation=LinearLayout.VERTICAL; setPadding(14,8,14,5)
   background=GradientDrawable().apply { cornerRadius=18f*resources.displayMetrics.density; setColor(Color.rgb(238,240,246)) }
  }
  val textRow=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
  miniTitle=TextView(this).apply { text="Aucune lecture"; textSize=14f; setTypeface(null,Typeface.BOLD); maxLines=1; ellipsize=android.text.TextUtils.TruncateAt.END }
  miniArtist=TextView(this).apply { text="Choisissez un titre"; textSize=12f; maxLines=1; ellipsize=android.text.TextUtils.TruncateAt.END }
  textRow.addView(miniTitle); textRow.addView(miniArtist)
  mini.addView(textRow)
  val timeRow=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL; gravity=Gravity.CENTER_VERTICAL }
  elapsedLabel=TextView(this).apply { text="0:00"; textSize=12f }
  durationLabel=TextView(this).apply { text="--:--"; textSize=12f; gravity=Gravity.END }
  timeRow.addView(elapsedLabel,LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1f))
  timeRow.addView(durationLabel,LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1f))
  mini.addView(timeRow)
  miniProgress=SeekBar(this).apply {
   max=1000; progress=0; isEnabled=false
   contentDescription="Position de lecture"
   setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
    override fun onStartTrackingTouch(bar: SeekBar) { draggingSeek=true }
    override fun onProgressChanged(bar: SeekBar, value: Int, fromUser: Boolean) {
     if(fromUser) {
      val d=controller?.duration ?: 0L
      if(d>0 && d!=androidx.media3.common.C.TIME_UNSET) elapsedLabel.text=formatTime((d*value)/1000)
     }
    }
    override fun onStopTrackingTouch(bar: SeekBar) {
     val d=controller?.duration ?: 0L
     if(d>0 && d!=androidx.media3.common.C.TIME_UNSET) controller?.seekTo((d*bar.progress)/1000)
     draggingSeek=false
    }
   })
  }
  mini.addView(miniProgress,LinearLayout.LayoutParams(-1,ViewGroup.LayoutParams.WRAP_CONTENT))
  mini.addView(playerBar)
  root.addView(mini,LinearLayout.LayoutParams(-1,ViewGroup.LayoutParams.WRAP_CONTENT).apply { setMargins(10,5,10,6) })
  setContentView(root)
  applyPalette()
  uiHandler.post(updateMini)
  podcastFolder = prefs.getString("podcastFolder", null)?.let(Uri::parse)
  selectedTree = prefs.getString("musicTree", null)?.let(Uri::parse)
  if(intent?.action == Intent.ACTION_SEND) showSharedLink(intent)
  val permission = if(Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE
  if(ContextCompat.checkSelfPermission(this, permission) != PackageManager.PERMISSION_GRANTED)
   ActivityCompat.requestPermissions(this, arrayOf(permission), 1) else connect()
 }
 private fun sortLabel(): String = when(sortMode) { 1 -> "Tri : ajout récent d’abord"; 2 -> "Tri : modification récente d’abord"; else -> "Tri : titre A–Z" }
 private fun accent(): Int = when(palette) {
  1 -> Color.rgb(194,48,100) // rose
  2 -> Color.rgb(13,128,113) // vert
  3 -> Color.rgb(113,75,176) // violet
  4 -> Color.rgb(128,99,203) // sombre
  else -> Color.rgb(48,99,174) // bleu
 }
 private val backgroundNames = arrayOf("Neutre", "Bleu ciel", "Rose poudré", "Lavande", "Vert sauge", "Sable", "Pêche", "Menthe", "Gris ardoise", "Noir")
 private val backgroundColors = intArrayOf(0xFFF7F8FA.toInt(),0xFF90CAF9.toInt(),0xFFF8BBD0.toInt(),0xFFD1C4E9.toInt(),0xFFA5D6A7.toInt(),0xFFFFE0B2.toInt(),0xFFFFAB91.toInt(),0xFFB2DFDB.toInt(),0xFF78909C.toInt(),0xFF20232A.toInt())
 private fun mixedBackground(choice: Int = backgroundChoice, opacity: Int = backgroundOpacity): Int {
  val base = if(palette==4) Color.rgb(22,24,30) else Color.WHITE
  val color = backgroundColors[choice.coerceIn(backgroundColors.indices)]
  val fraction = opacity.coerceIn(0,100) / 100f
  fun mix(a:Int,b:Int) = (a*(1f-fraction)+b*fraction).toInt().coerceIn(0,255)
  return Color.rgb(mix(Color.red(base),Color.red(color)),mix(Color.green(base),Color.green(color)),mix(Color.blue(base),Color.blue(color)))
 }
 private fun backgroundTextColor(): Int {
  val c=mixedBackground()
  val luminance=(Color.red(c)*299+Color.green(c)*587+Color.blue(c)*114)/1000
  return if(luminance<145) Color.WHITE else Color.rgb(27,29,34)
 }
 private fun applyPalette() {
  if(!::rootLayout.isInitialized) return
  val dark = palette == 4
  val background = mixedBackground()
  val foreground = backgroundTextColor()
  rootLayout.setBackgroundColor(background)
  headingView.setTextColor(foreground)
  status.setTextColor(foreground)
  list.setBackgroundColor(background)
  val tint = ColorStateList.valueOf(accent())
  fun tintButtons(group: LinearLayout) {
   for(i in 0 until group.childCount) (group.getChildAt(i) as? MaterialButton)?.backgroundTintList = tint
  }
  tintButtons(toolbar)
  for(i in 0 until playerBar.childCount) (playerBar.getChildAt(i) as? MaterialButton)?.apply {
   backgroundTintList=ColorStateList.valueOf(if(dark) Color.rgb(55,58,69) else Color.rgb(238,240,246))
   setTextColor(if(dark) Color.WHITE else accent())
  }
  miniTitle.setTextColor(foreground)
  miniArtist.setTextColor(if(dark) Color.LTGRAY else Color.DKGRAY)
  elapsedLabel.setTextColor(if(dark) Color.LTGRAY else Color.DKGRAY)
  durationLabel.setTextColor(if(dark) Color.LTGRAY else Color.DKGRAY)
  miniProgress.progressTintList=ColorStateList.valueOf(accent())
  miniProgress.thumbTintList=ColorStateList.valueOf(accent())
  settingsButton.backgroundTintList = ColorStateList.valueOf(background)
  settingsButton.setTextColor(accent())
  sortButton.backgroundTintList = tint
  viewButton.backgroundTintList = tint
  tabs.setTabTextColors(foreground, accent())
  tabs.setSelectedTabIndicatorColor(accent())
  list.invalidateViews()
 }
 private fun showSettings() {
  val options = arrayOf("Bleu classique", "Rose framboise", "Vert émeraude", "Violet", "Sombre violet")
  val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(24,12,24,8) }
  val colors = Spinner(this).apply { adapter = ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,options); setSelection(palette) }
  box.addView(TextView(this).apply { text="Couleur de l’application"; textSize=15f })
  box.addView(colors)
  box.addView(TextView(this).apply { text="Couleur du fond"; textSize=15f; setPadding(0,12,0,2) })
  val backgrounds=Spinner(this).apply {
   adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,backgroundNames)
   setSelection(backgroundChoice)
  }
  box.addView(backgrounds)
  val opacityLabel=TextView(this).apply { text="Intensité du fond : $backgroundOpacity %"; textSize=14f }
  box.addView(opacityLabel)
  val opacityBar=SeekBar(this).apply { max=100; progress=backgroundOpacity }
  box.addView(opacityBar)
  val preview=TextView(this).apply {
   text="Aperçu du fond  •  ClairAudio"; textSize=15f; gravity=Gravity.CENTER; minHeight=(60*resources.displayMetrics.density).toInt()
  }
  fun refreshPreview() {
   val color=mixedBackground(backgrounds.selectedItemPosition,opacityBar.progress)
   preview.setBackgroundColor(color)
   val luminance=(Color.red(color)*299+Color.green(color)*587+Color.blue(color)*114)/1000
   preview.setTextColor(if(luminance<145) Color.WHITE else Color.BLACK)
   opacityLabel.text="Intensité du fond : ${opacityBar.progress} %"
  }
  opacityBar.setOnSeekBarChangeListener(object: SeekBar.OnSeekBarChangeListener {
   override fun onProgressChanged(bar:SeekBar,value:Int,fromUser:Boolean) { refreshPreview() }
   override fun onStartTrackingTouch(bar:SeekBar) {}
   override fun onStopTrackingTouch(bar:SeekBar) {}
  })
  backgrounds.onItemSelectedListener=object: android.widget.AdapterView.OnItemSelectedListener {
   override fun onItemSelected(parent:android.widget.AdapterView<*>?,view:android.view.View?,position:Int,id:Long) { refreshPreview() }
   override fun onNothingSelected(parent:android.widget.AdapterView<*>?) {}
  }
  box.addView(preview)
  refreshPreview()
  box.addView(TextView(this).apply { text="0 % : fond neutre ; 100 % : couleur choisie. Le fond reste opaque pour préserver la lisibilité."; textSize=12f })
  fun check(label:String,checked:Boolean): CheckBox = CheckBox(this).apply { text=label; isChecked=checked; box.addView(this) }
  val dense=check("Liste compacte (police 13 sp, lignes moins hautes)",compact)
  val artists=check("Afficher l’artiste sous les titres",showArtist)
  val grid=check("Affichage en grille par défaut",gridMode)
  val random=check("Lecture aléatoire activée",shuffle)
  val sorts=arrayOf("Titre A-Z", "Ajout récent en premier", "Modification récente en premier")
  box.addView(TextView(this).apply { text="Tri par défaut"; textSize=15f })
  val sorting=Spinner(this).apply { adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,sorts); setSelection(sortMode) }
  box.addView(sorting)
  androidx.appcompat.app.AlertDialog.Builder(this).setTitle("Paramètres ClairAudio")
   .setView(ScrollView(this).apply { addView(box) })
   .setNegativeButton("Annuler",null)
   .setPositiveButton("Enregistrer") { _, _ ->
    palette=colors.selectedItemPosition; compact=dense.isChecked; showArtist=artists.isChecked
    backgroundChoice=backgrounds.selectedItemPosition; backgroundOpacity=opacityBar.progress
    gridMode=grid.isChecked; shuffle=random.isChecked; sortMode=sorting.selectedItemPosition
    prefs.edit().putInt("palette",palette).putInt("backgroundChoice",backgroundChoice).putInt("backgroundOpacity",backgroundOpacity).putBoolean("compact",compact)
     .putBoolean("showArtist",showArtist).putBoolean("gridMode",gridMode)
     .putBoolean("shuffle",shuffle).putInt("sortMode",sortMode).apply()
    list.numColumns=if(gridMode) 2 else 1
    list.verticalSpacing=if(gridMode) 10 else 2
    list.horizontalSpacing=if(gridMode) 10 else 0
    controller?.shuffleModeEnabled=shuffle
    shuffleButton.text=if(shuffle) "Aléatoire : oui" else "Aléatoire : non"
    viewButton.text=if(gridMode) "Affichage : icônes" else "Affichage : liste"
    sortButton.text=sortLabel()
    applyPalette(); if(tab==2) renderFolders() else render()
   }.show()
 }
 private fun connect() {
  val future = MediaController.Builder(this, SessionToken(this, ComponentName(this, MusicService::class.java))).buildAsync()
  future.addListener({ try { controller = future.get(); controller?.shuffleModeEnabled = shuffle; loadSongs() } catch(e:Exception) { status.text = "Erreur lecteur : ${e.message}" } }, MoreExecutors.directExecutor())
 }
 private fun loadSongs() {
  try { entries = Library.entries(this); status.text = "${entries.size} fichiers audio indexés"; render() }
  catch(e:Exception) { status.text = "Erreur bibliothèque : ${e.message}" }
 }
 private fun showRows(rows: List<Pair<String, () -> Unit>>) {
  visibleItems = rows
  list.adapter = object : ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, rows.map { it.first }) {
   override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
    val view = super.getView(position, convertView, parent)
    (view as? TextView)?.apply {
     setTextColor(backgroundTextColor()); setTextSize(TypedValue.COMPLEX_UNIT_SP, if(compact) 13f else 14f)
     setPadding(22, if(compact) 9 else 14, 18, if(compact) 9 else 14); minHeight = ((if(gridMode) 96 else if(compact) 54 else 68) * resources.displayMetrics.density).toInt()
     maxLines = if(gridMode) 3 else 2
     ellipsize = android.text.TextUtils.TruncateAt.END
     gravity = if(gridMode) Gravity.CENTER else Gravity.CENTER_VERTICAL
     setBackgroundColor(mixedBackground())
    }
    return view
   }
  }
 }
 private fun play(items: List<MediaItem>, index: Int) {
  if(items.isEmpty()) return
  controller?.apply { setMediaItems(items, index.coerceIn(0, items.lastIndex), 0); shuffleModeEnabled = shuffle; prepare(); play() }
 }
 private fun order(items: List<AudioEntry>): List<AudioEntry> = when(sortMode) {
  1 -> items.sortedWith(compareByDescending<AudioEntry> { it.added }.thenByDescending { it.modified })
  2 -> items.sortedWith(compareByDescending<AudioEntry> { it.modified }.thenByDescending { it.added })
  else -> items.sortedBy { (it.item.mediaMetadata.title ?: "").toString().lowercase() }
 }
 private fun render() {
  if(!::list.isInitialized) return
  when(tab) {
   0 -> {
    val ordered = order(entries)
    showRows(ordered.mapIndexed { i, e -> (if(showArtist) "${e.item.mediaMetadata.title}  ·  ${e.item.mediaMetadata.artist}" else "${e.item.mediaMetadata.title}") to { play(ordered.map { it.item }, i) } })
   }
   1 -> {
    val artists = entries.groupBy { (it.item.mediaMetadata.artist ?: "Artiste inconnu").toString() }.toSortedMap(String.CASE_INSENSITIVE_ORDER)
    showRows(artists.map { (name, tracks) -> "$name  (${tracks.size})" to { showArtist(name, tracks) } })
   }
   else -> renderFolders()
  }
 }
 private fun showArtist(name: String, tracks: List<AudioEntry>) {
  status.text = name
  val ordered = order(tracks)
  showRows(listOf("← Tous les artistes" to { status.text = "${entries.size} fichiers audio indexés"; render() }) + ordered.mapIndexed { i, e -> "${e.item.mediaMetadata.title}" to { play(ordered.map { it.item }, i) } })
 }
 private fun renderFolders() {
  try { renderFoldersSafe() } catch(e:Exception) {
   currentFolder = null; folderHistory.clear()
   status.text = "Navigation impossible : ${e.message ?: "dossier non accessible"}"
   showRows(listOf("← Retour aux dossiers" to { renderFolders() }))
  }
 }
 private fun renderFoldersSafe() {
  val rows = mutableListOf<Pair<String, () -> Unit>>()
  if(currentFolder != null) {
   val folder = currentFolder ?: return
   status.text = "Dossier : ${folder.name}"
   rows.add("← Retour" to {
    currentFolder = if(folderHistory.isNotEmpty()) folderHistory.removeAt(folderHistory.lastIndex) else null
    renderFolders()
   })
   val children = try { folder.listFiles().toList() } catch(e:Exception) {
    status.text = "Dossier inaccessible : ${e.message ?: "autorisation manquante"}"
    emptyList()
   }
   children.filter { it.isDirectory }.sortedBy { it.name?.lowercase() }.forEach { child -> rows.add("📁 ${child.name}" to { folderHistory.add(folder); currentFolder = child; renderFolders() }) }
   val audio = children.filter { it.isFile && Library.isAudio(it.name ?: "") }.sortedByDescending { it.lastModified() }
   val items = audio.map { doc -> MediaItem.Builder().setMediaId(doc.uri.toString()).setUri(doc.uri).setMediaMetadata(androidx.media3.common.MediaMetadata.Builder().setTitle(doc.name ?: "Audio").setIsPlayable(true).build()).build() }
   audio.forEachIndexed { i, doc -> rows.add("♪ ${doc.name}" to { play(items, i) }) }
  } else {
   status.text = "Choisis un dossier ou parcours les fichiers indexés"
   rows.add("＋ Choisir un dossier musical (mémoire ou carte SD)" to { pickFolder(requestTree, selectedTree) })
   rows.add("⚙ Choisir / modifier le dossier Podcasts" to { pickFolder(requestPodcast, podcastFolder) })
   selectedTree?.let { uri -> rows.add("📁 Dossier musical sélectionné" to { folderHistory.clear(); currentFolder = DocumentFile.fromTreeUri(this, uri); renderFolders() }) }
   podcastFolder?.let { uri -> rows.add("📁 Podcasts" to { folderHistory.clear(); currentFolder = DocumentFile.fromTreeUri(this, uri); renderFolders() }) }
   entries.groupBy { "${it.volume} / ${it.folder}" }.toSortedMap(String.CASE_INSENSITIVE_ORDER).forEach { (folder, tracks) ->
    rows.add("📁 $folder (${tracks.size})" to { showIndexedFolder(folder, tracks) })
   }
  }
  showRows(rows)
 }
 private fun showIndexedFolder(name: String, tracks: List<AudioEntry>) {
  status.text = name
  val ordered = order(tracks)
  showRows(listOf("← Dossiers" to { renderFolders() }) + ordered.mapIndexed { i, e -> "♪ ${e.item.mediaMetadata.title}" to { play(ordered.map { it.item }, i) } })
 }
 private fun pickFolder(code: Int, uri: Uri?) {
  val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
   addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
   uri?.let { putExtra(DocumentsContract.EXTRA_INITIAL_URI, it) }
  }
  startActivityForResult(intent, code)
 }
 override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
  super.onActivityResult(requestCode, resultCode, data)
  if(resultCode != RESULT_OK || requestCode !in listOf(requestTree, requestPodcast)) return
  val uri = data?.data ?: return
  try {
   val flags = data.flags and (Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
   contentResolver.takePersistableUriPermission(uri, flags)
   if(requestCode == requestPodcast) { podcastFolder = uri; prefs.edit().putString("podcastFolder", uri.toString()).apply() }
   else { selectedTree = uri; prefs.edit().putString("musicTree", uri.toString()).apply() }
   folderHistory.clear(); currentFolder = DocumentFile.fromTreeUri(this, uri); renderFolders()
  } catch(e:Exception) { status.text = "Impossible d'accéder au dossier : ${e.message}" }
 }
 private fun showSharedLink(shared: Intent) {
  val text = shared.getStringExtra(Intent.EXTRA_TEXT) ?: return
  android.app.AlertDialog.Builder(this).setTitle("Lien reçu").setMessage("Lien partagé : $text\n\nLe téléchargement YouTube n'est pas intégré.").setPositiveButton("OK", null).show()
 }
 override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); setIntent(intent); if(intent.action == Intent.ACTION_SEND) showSharedLink(intent) }
 override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
  super.onRequestPermissionsResult(requestCode, permissions, grantResults)
  if(requestCode == 1 && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) connect()
  else status.text = "Autorise l'accès aux fichiers audio dans les paramètres Android."
 }
 override fun onDestroy() { uiHandler.removeCallbacks(updateMini); controller?.release(); super.onDestroy() }
}
