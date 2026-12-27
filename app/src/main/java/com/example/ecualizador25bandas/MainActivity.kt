package com.example.ecualizador25bandas

import android.media.audiofx.DynamicsProcessing
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val EQ_FREQUENCIES = floatArrayOf(
    25f, 31.5f, 40f, 50f, 63f, 80f, 100f, 125f,
    160f, 200f, 250f, 315f, 400f, 500f, 630f, 800f,
    1000f, 1250f, 1600f, 2000f, 2500f, 3150f, 4000f, 6300f, 12500f
)

val EQ_LABELS = listOf(
    "25", "31", "40", "50", "63", "80", "100", "125",
    "160", "200", "250", "315", "400", "500", "630", "800",
    "1k", "1.2k", "1.6k", "2k", "2.5k", "3.1k", "4k", "6.3k", "12.5k"
)

data class EqPreset(val name: String, val gains: List<Float>)

val GENERAL_PRESETS = listOf(
    EqPreset("Plano", List(25) { 0f }),
    EqPreset("Rock", listOf(4f, 4f, 3f, 3f, 2f, 2f, 1f, 0f, -1f, -2f, -2f, -1f, 0f, 1f, 2f, 3f, 3f, 2f, 2f, 3f, 4f, 4f, 3f, 2f, 2f)),
    EqPreset("Metal", listOf(6f, 6f, 5f, 5f, 4f, 3f, 2f, 1f, -2f, -3f, -4f, -4f, -3f, -2f, -1f, 0f, 2f, 3f, 4f, 5f, 5f, 4f, 4f, 3f, 2f)),
    EqPreset("Full Graves", listOf(9f, 9f, 8f, 8f, 7f, 6f, 4f, 2f, 1f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f))
)

val GUITAR_PRESETS = listOf(
    EqPreset("Lead / Solo", listOf(-6f, -6f, -5f, -4f, -2f, 0f, 0f, 1f, 1f, 2f, 2f, 3f, 4f, 5f, 6f, 6f, 6f, 5f, 4f, 3f, 2f, 1f, 0f, -2f, -4f)),
    EqPreset("Rítmica Metal", listOf(-5f, -5f, -4f, -2f, 2f, 4f, 5f, 4f, 2f, 0f, -2f, -4f, -5f, -4f, -3f, -1f, 1f, 2f, 4f, 5f, 5f, 4f, 2f, -1f, -3f)),
    EqPreset("Hard Rock", listOf(-4f, -4f, -3f, -2f, 1f, 2f, 3f, 2f, 1f, 0f, 1f, 2f, 3f, 4f, 4f, 3f, 3f, 2f, 2f, 3f, 3f, 2f, 1f, -1f, -2f)),
    EqPreset("Clean / Cristalino", listOf(-3f, -3f, -2f, -1f, 0f, 1f, 2f, 2f, 1f, 0f, -1f, -1f, 0f, 0f, 1f, 1f, 2f, 2f, 3f, 4f, 4f, 5f, 5f, 4f, 3f))
)

class EqAudioEngine {
    private var dp: DynamicsProcessing? = null

    init {
        try {
            val config = DynamicsProcessing.Config.Builder(
                DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                1,
                true, EQ_FREQUENCIES.size,
                false, 0,
                false, 0,
                true
            ).build()
            dp = DynamicsProcessing(0, 0, config).apply {
                enabled = true
            }
            EQ_FREQUENCIES.forEachIndexed { index, freq ->
                dp?.setPreEqBandAllChannelsTo(index, DynamicsProcessing.EqBand(true, freq, 0f))
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun setBand(index: Int, gainDb: Float) {
        val clamped = gainDb.coerceIn(-12f, 12f)
        dp?.setPreEqBandAllChannelsTo(index, DynamicsProcessing.EqBand(true, EQ_FREQUENCIES[index], clamped))
    }

    fun setMasterGain(gainDb: Float) {
        dp?.setInputGainAllChannelsTo(gainDb.coerceIn(-15f, 15f))
    }

    fun setEnabled(isEnabled: Boolean) {
        dp?.enabled = isEnabled
    }

    fun release() {
        dp?.release()
    }
}

class MainActivity : ComponentActivity() {
    private lateinit var eqEngine: EqAudioEngine

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        eqEngine = EqAudioEngine()

        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = Color(0xFF121212)
                ) {
                    EqualizerScreen(eqEngine)
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        eqEngine.release()
    }
}

@Composable
fun EqualizerScreen(eqEngine: EqAudioEngine) {
    val bands = remember { mutableStateListOf(*Array(25) { 0f }) }
    var isEnabled by remember { mutableStateOf(true) }
    var masterGain by remember { mutableFloatStateOf(0f) }
    var bassBoost by remember { mutableFloatStateOf(0f) }
    var selectedTab by remember { mutableIntStateOf(0) }

    fun applyPreset(preset: EqPreset) {
        preset.gains.forEachIndexed { i, g ->
            bands[i] = g
            eqEngine.setBand(i, g)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "EQ 25 Bandas Pro",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFFF9800)
            )
            Switch(
                checked = isEnabled,
                onCheckedChange = {
                    isEnabled = it
                    eqEngine.setEnabled(it)
                }
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        TabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Estilos") }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Guitarra Eléctrica") }
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        val currentPresets = if (selectedTab == 0) GENERAL_PRESETS else GUITAR_PRESETS
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            currentPresets.forEach { preset ->
                Button(
                    onClick = { applyPreset(preset) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (selectedTab == 1) Color(0xFFD84315) else Color(0xFF1E88E5)
                    )
                ) {
                    Text(preset.name, color = Color.White, fontSize = 13.sp)
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "Deslizá hacia los lados para ver las 25 bandas (-12 dB a +12 dB)",
            fontSize = 12.sp,
            color = Color.LightGray
        )
        Spacer(modifier = Modifier.height(8.dp))

        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(Color(0xFF1E1E1E)),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            itemsIndexed(EQ_LABELS) { index, label ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxHeight()
                ) {
                    Text(
                        text = "${bands[index].toInt()} dB",
                        fontSize = 10.sp,
                        color = Color(0xFFFFB74D)
                    )
                    Slider(
                        value = bands[index],
                        onValueChange = { newVal ->
                            bands[index] = newVal
                            eqEngine.setBand(index, newVal)
                        },
                        valueRange = -12f..12f,
                        modifier = Modifier
                            .graphicsLayer {
                                rotationZ = 270f
                                transformOrigin = TransformOrigin(0f, 0f)
                            }
                            .layout { measurable, constraints ->
                                val placeable = measurable.measure(
                                    Constraints(
                                        minWidth = constraints.minHeight,
                                        maxWidth = constraints.maxHeight,
                                        minHeight = constraints.minWidth,
                                        maxHeight = constraints.maxHeight
                                    )
                                )
                                layout(placeable.height, placeable.width) {
                                    placeable.place(-placeable.width, 0)
                                }
                            }
                            .width(220.dp)
                            .height(36.dp)
                    )
                    Text(
                        text = label,
                        fontSize = 11.sp,
                        color = Color.White,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text("Refuerzo de Graves: +${bassBoost.toInt()} dB", color = Color.White, fontSize = 14.sp)
        Slider(
            value = bassBoost,
            onValueChange = { value ->
                bassBoost = value
                for (i in 0..5) {
                    bands[i] = value
                    eqEngine.setBand(i, value)
                }
            },
            valueRange = 0f..12f
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text("Volumen / Pre-amp: ${masterGain.toInt()} dB", color = Color.White, fontSize = 14.sp)
        Slider(
            value = masterGain,
            onValueChange = { value ->
                masterGain = value
                eqEngine.setMasterGain(value)
            },
            valueRange = -15f..15f
        )
    }
}
