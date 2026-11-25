package com.example.androidapp.pages.covergame

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.androidapp.R
import kotlinx.coroutines.delay

val VcrFontFamily = FontFamily(Font(R.font.vcr_osd_mono))

class ClickerSoundPlayer(context: Context) {
    private val soundPool: SoundPool
    private var clickSoundId: Int = 0
    private var shopSoundId: Int = 0

    init {
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        soundPool = SoundPool.Builder()
            .setMaxStreams(5)
            .setAudioAttributes(audioAttributes)
            .build()

        try {
            clickSoundId = soundPool.load(context, R.raw.click_sound, 1)
            shopSoundId = soundPool.load(context, R.raw.shop_sound, 1)
        } catch (_: Exception) {}
    }

    fun playClick() {
        if (clickSoundId != 0) {
            soundPool.play(clickSoundId, 1.0f, 1.0f, 0, 0, 1.0f)
        }
    }

    fun playShop() {
        if (shopSoundId != 0) {
            soundPool.play(shopSoundId, 1.0f, 1.0f, 0, 0, 1.0f)
        }
    }

    fun release() {
        try {
            soundPool.release()
        } catch (_: Exception) {}
    }
}

class BackgroundMusicPlayer(context: Context) {
    private var mediaPlayer: MediaPlayer? = null
    var isMuted by mutableStateOf(false)
        private set

    init {
        try {
            mediaPlayer = MediaPlayer.create(context, R.raw.bg_music)?.apply {
                isLooping = true
                setVolume(0.35f, 0.35f)
            }
        } catch (_: Exception) {}
    }

    fun start() {
        try {
            if (!isMuted && mediaPlayer?.isPlaying == false) {
                mediaPlayer?.start()
            }
        } catch (_: Exception) {}
    }

    fun pause() {
        try {
            if (mediaPlayer?.isPlaying == true) {
                mediaPlayer?.pause()
            }
        } catch (_: Exception) {}
    }

    fun toggleMute() {
        isMuted = !isMuted
        try {
            if (isMuted) {
                mediaPlayer?.pause()
            } else {
                mediaPlayer?.start()
            }
        } catch (_: Exception) {}
    }

    fun release() {
        try {
            mediaPlayer?.stop()
            mediaPlayer?.release()
            mediaPlayer = null
        } catch (_: Exception) {}
    }
}

data class ClickerUpgrade(
    val id: String,
    val name: String,
    val description: String,
    val baseCost: Long,
    val cpsIncrement: Double,
    val clickIncrement: Long = 0,
    val count: Int = 0
) {
    val currentCost: Long
        get() = (baseCost * Math.pow(1.15, count.toDouble())).toLong()
}

@Composable
fun ScrollingGameBackground(
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "bg_scroll_trans")
    val offset by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1000f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "bg_scroll_offset"
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFF1E1035),
                    Color(0xFF2E124D),
                    Color(0xFF18204D),
                    Color(0xFF0F1A36)
                ),
                start = Offset((offset % w), 0f),
                end = Offset(((offset % w) + w), h)
            )
        )

        val stripeStep = 80.dp.toPx()
        val totalSpan = w + h + stripeStep * 2
        var x = -h - stripeStep + (offset % (stripeStep * 2))

        while (x < totalSpan) {
            drawLine(
                color = Color(0xFF8B5CF6).copy(alpha = 0.08f),
                start = Offset(x, 0f),
                end = Offset(x + h, h),
                strokeWidth = stripeStep / 2
            )
            drawLine(
                color = Color(0xFF06B6D4).copy(alpha = 0.05f),
                start = Offset(x + stripeStep / 2, 0f),
                end = Offset(x + stripeStep / 2 + h, h),
                strokeWidth = stripeStep / 4
            )
            x += stripeStep * 2
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IdleClickerScreen(
    onContactUsClick: () -> Unit = {},
    onVoiceAccess: () -> Unit = {},
    onVoiceDuress: () -> Unit = {},
    onVoiceCancel: () -> Unit = {},
    onSwitchCoverApp: ((String) -> Unit)? = null
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val prefs = remember { context.getSharedPreferences("idle_clicker_prefs", Context.MODE_PRIVATE) }
    val diamondBitmap = ImageBitmap.imageResource(id = R.drawable.diamond)
    val diamondButtonBitmap = ImageBitmap.imageResource(id = R.drawable.diamond_button)

    val soundPlayer = remember(context) { ClickerSoundPlayer(context) }
    DisposableEffect(soundPlayer) {
        onDispose { soundPlayer.release() }
    }

    val bgMusicPlayer = remember(context) { BackgroundMusicPlayer(context) }
    DisposableEffect(lifecycleOwner, bgMusicPlayer) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> bgMusicPlayer.start()
                Lifecycle.Event.ON_PAUSE -> bgMusicPlayer.pause()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        bgMusicPlayer.start()

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            bgMusicPlayer.release()
        }
    }

    var gems by remember { mutableStateOf(prefs.getLong("gems", 0L).toDouble()) }
    var clickPower by remember { mutableStateOf(prefs.getLong("click_power", 1L)) }
    var totalClicks by remember { mutableStateOf(prefs.getLong("total_clicks", 0L)) }
    var totalGemsEarned by remember { mutableStateOf(prefs.getLong("total_gems_earned", 0L).toDouble()) }
    var prestigeRelics by remember { mutableStateOf(prefs.getLong("prestige_relics", 0L)) }

    var selectedTab by remember { mutableIntStateOf(0) }
    var showAscendDialog by remember { mutableStateOf(false) }

    // Covert secret tap handling
    var secretTapCount by remember { mutableIntStateOf(0) }
    var lastTapTime by remember { mutableLongStateOf(0L) }

    fun handleSecretTap() {
        val now = System.currentTimeMillis()
        if (now - lastTapTime < 1000) {
            secretTapCount++
        } else {
            secretTapCount = 1
        }
        lastTapTime = now

        if (secretTapCount >= 5) {
            secretTapCount = 0
            onContactUsClick()
        }
    }

    val upgrades = remember {
        mutableStateListOf(
            ClickerUpgrade("pickaxe", "Sharpen Pickaxe", "+1 Gem per Click", 15L, 0.0, clickIncrement = 1L, count = prefs.getInt("upg_pickaxe", 0)),
            ClickerUpgrade("auto_miner", "Auto Miner", "+1 Gem / sec", 25L, 1.0, count = prefs.getInt("upg_auto_miner", 0)),
            ClickerUpgrade("chisel", "Golden Pickaxe", "+5 Gems per Click", 100L, 0.0, clickIncrement = 5L, count = prefs.getInt("upg_chisel", 0)),
            ClickerUpgrade("gem_refinery", "Gem Mine", "+8 Gems / sec", 250L, 8.0, count = prefs.getInt("upg_gem_refinery", 0)),
            ClickerUpgrade("laser_drill", "Laser Drill", "+40 Gems / sec", 1200L, 40.0, count = prefs.getInt("upg_laser_drill", 0)),
            ClickerUpgrade("quantum_excavator", "Quantum Excavator", "+200 Gems / sec", 6000L, 200.0, count = prefs.getInt("upg_quantum_excavator", 0))
        )
    }

    val relicMultiplier by remember {
        derivedStateOf { 1.0 + (prestigeRelics * 0.15) }
    }

    val rawCps by remember {
        derivedStateOf {
            upgrades.sumOf { it.cpsIncrement * it.count }
        }
    }

    val effectiveCps by remember {
        derivedStateOf { rawCps * relicMultiplier }
    }

    val effectiveClickPower by remember {
        derivedStateOf { (clickPower * relicMultiplier).toLong().coerceAtLeast(1L) }
    }

    val relicsToEarn by remember {
        derivedStateOf {
            val totalEarnable = (totalGemsEarned / 10000.0).toLong()
            (totalEarnable - prestigeRelics).coerceAtLeast(0L)
        }
    }

    fun saveState() {
        prefs.edit()
            .putLong("gems", gems.toLong())
            .putLong("click_power", clickPower)
            .putLong("total_clicks", totalClicks)
            .putLong("total_gems_earned", totalGemsEarned.toLong())
            .putLong("prestige_relics", prestigeRelics)
            .apply {
                upgrades.forEach { putInt("upg_${it.id}", it.count) }
            }.apply()
    }

    // Auto mining loop
    LaunchedEffect(effectiveCps) {
        while (true) {
            delay(100)
            if (effectiveCps > 0) {
                val added = effectiveCps / 10.0
                gems += added
                totalGemsEarned += added
            }
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(5000)
            saveState()
        }
    }

    var isPressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.88f else 1.0f,
        animationSpec = spring(dampingRatio = 0.4f),
        label = "gem_scale"
    )

    fun onGemClicked() {
        isPressed = true
        gems += effectiveClickPower
        totalGemsEarned += effectiveClickPower
        totalClicks += 1
        soundPlayer.playClick()
        saveState()
    }

    LaunchedEffect(isPressed) {
        if (isPressed) {
            delay(80)
            isPressed = false
        }
    }

    CompositionLocalProvider(
        LocalTextStyle provides TextStyle(fontFamily = VcrFontFamily)
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = { handleSecretTap() }
                                )
                        ) {
                            Image(
                                bitmap = diamondBitmap,
                                contentDescription = null,
                                filterQuality = FilterQuality.None,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Gem Miner Idle", fontWeight = FontWeight.Bold, fontFamily = VcrFontFamily)
                        }
                    },
                    actions = {
                        IconButton(onClick = { bgMusicPlayer.toggleMute() }) {
                            Icon(
                                imageVector = if (bgMusicPlayer.isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = "Toggle Music"
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.9f)
                    )
                )
            },
            bottomBar = {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.95f)) {
                    NavigationBarItem(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        icon = { Icon(Icons.Default.TouchApp, contentDescription = "Mine") },
                        label = { Text("Mine", fontFamily = VcrFontFamily) }
                    )
                    NavigationBarItem(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        icon = { Icon(Icons.Default.ShoppingBag, contentDescription = "Shop") },
                        label = { Text("Shop", fontFamily = VcrFontFamily) }
                    )
                    NavigationBarItem(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        icon = { Icon(Icons.Default.BarChart, contentDescription = "Stats") },
                        label = { Text("Stats", fontFamily = VcrFontFamily) }
                    )
                }
            }
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                ScrollingGameBackground()

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                ) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { handleSecretTap() }
                            ),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f)
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Image(
                                    bitmap = diamondBitmap,
                                    contentDescription = null,
                                    filterQuality = FilterQuality.None,
                                    modifier = Modifier.size(36.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "${gems.toLong()} Gems",
                                    fontSize = 32.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = VcrFontFamily,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${String.format("%.1f", effectiveCps)} gems/sec  •  +$effectiveClickPower per click" + if (prestigeRelics > 0) " (${(prestigeRelics * 15)}% Boost)" else "",
                                fontSize = 14.sp,
                                fontFamily = VcrFontFamily,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    when (selectedTab) {
                        0 -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(240.dp)
                                        .scale(scale)
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null,
                                            onClick = { onGemClicked() }
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Image(
                                        bitmap = diamondButtonBitmap,
                                        contentDescription = "Gem Button Frame",
                                        filterQuality = FilterQuality.None,
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Fit
                                    )

                                    Image(
                                        bitmap = diamondBitmap,
                                        contentDescription = "Tap Gem",
                                        filterQuality = FilterQuality.None,
                                        modifier = Modifier.size(110.dp),
                                        contentScale = ContentScale.Fit
                                    )
                                }

                                Spacer(modifier = Modifier.height(32.dp))

                                Text(
                                    text = "Tap the Gem to mine resources!",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Medium,
                                    fontFamily = VcrFontFamily,
                                    color = Color.White.copy(alpha = 0.9f)
                                )
                            }
                        }

                        1 -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "Upgrades & Mining Equipment",
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = VcrFontFamily,
                                    color = Color.White
                                )

                                upgrades.forEachIndexed { index, upgrade ->
                                    val cost = upgrade.currentCost
                                    val canAfford = gems >= cost

                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = CardDefaults.cardColors(
                                            containerColor = if (canAfford) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.9f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                                        )
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(16.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "${upgrade.name} (Owned: ${upgrade.count})",
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 16.sp,
                                                    fontFamily = VcrFontFamily
                                                )
                                                Text(
                                                    text = upgrade.description,
                                                    fontSize = 13.sp,
                                                    fontFamily = VcrFontFamily,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Text(
                                                    text = "Cost: $cost Gems",
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontFamily = VcrFontFamily,
                                                    color = if (canAfford) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                                                )
                                            }

                                            Button(
                                                onClick = {
                                                    if (gems >= cost) {
                                                        gems -= cost
                                                        val newCount = upgrade.count + 1
                                                        upgrades[index] = upgrade.copy(count = newCount)
                                                        if (upgrade.clickIncrement > 0) {
                                                            clickPower += upgrade.clickIncrement
                                                        }
                                                        soundPlayer.playShop()
                                                        saveState()
                                                    }
                                                },
                                                enabled = canAfford
                                            ) {
                                                Text("Buy", fontFamily = VcrFontFamily)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        2 -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Text(
                                    text = "Mining Statistics",
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = VcrFontFamily,
                                    color = Color.White
                                )

                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.9f)
                                    )
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text("Total Clicks: $totalClicks", fontSize = 15.sp, fontFamily = VcrFontFamily)
                                        Text("Total Gems Mined: ${totalGemsEarned.toLong()}", fontSize = 15.sp, fontFamily = VcrFontFamily)
                                        Text("Effective Click Power: +$effectiveClickPower", fontSize = 15.sp, fontFamily = VcrFontFamily)
                                        Text("Effective Gems Per Second: ${String.format("%.1f", effectiveCps)}", fontSize = 15.sp, fontFamily = VcrFontFamily)
                                    }
                                }

                                Text(
                                    text = "Endgame Portal (Ascension)",
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = VcrFontFamily,
                                    color = Color.White
                                )

                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.9f)
                                    )
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text("🔮 Cosmic Relics Owned: $prestigeRelics", fontSize = 16.sp, fontWeight = FontWeight.Bold, fontFamily = VcrFontFamily)
                                        Text("⚡ Permanent Boost: +${(prestigeRelics * 15)}% Income", fontSize = 14.sp, fontFamily = VcrFontFamily)
                                        Text("✨ Relics Available on Ascension: +$relicsToEarn", fontSize = 14.sp, fontFamily = VcrFontFamily)

                                        Spacer(modifier = Modifier.height(8.dp))

                                        Button(
                                            onClick = { showAscendDialog = true },
                                            enabled = relicsToEarn > 0,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                if (relicsToEarn > 0) "🔮 Ascend to Portal (+${relicsToEarn} Relics)" else "Mine 10,000 Total Gems to Ascend",
                                                fontFamily = VcrFontFamily
                                            )
                                        }
                                    }
                                }

                                OutlinedButton(
                                    onClick = {
                                        prefs.edit().clear().apply()
                                        gems = 0.0
                                        clickPower = 1L
                                        totalClicks = 0L
                                        totalGemsEarned = 0.0
                                        prestigeRelics = 0L
                                        upgrades.forEachIndexed { idx, upg ->
                                            upgrades[idx] = upg.copy(count = 0)
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                                ) {
                                    Text("Reset Game Progress", fontFamily = VcrFontFamily)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAscendDialog) {
        AlertDialog(
            onDismissRequest = { showAscendDialog = false },
            title = {
                Text("🔮 Ascend to Galaxy Portal", fontFamily = VcrFontFamily, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    "Ascending resets your current gems and equipment upgrades, but awards you +$relicsToEarn Cosmic Relics!\n\nEach Cosmic Relic permanently boosts all future click power and auto-mining income by +15%.",
                    fontFamily = VcrFontFamily
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        prestigeRelics += relicsToEarn
                        gems = 0.0
                        clickPower = 1L
                        upgrades.forEachIndexed { idx, upg ->
                            upgrades[idx] = upg.copy(count = 0)
                        }
                        saveState()
                        showAscendDialog = false
                    }
                ) {
                    Text("Ascend Now (+${relicsToEarn} Relics)", fontFamily = VcrFontFamily)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAscendDialog = false }) {
                    Text("Cancel", fontFamily = VcrFontFamily)
                }
            }
        )
    }
}
