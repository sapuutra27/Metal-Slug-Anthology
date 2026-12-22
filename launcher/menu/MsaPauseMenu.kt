package com.armsx2.msa

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.armsx2.R
import com.armsx2.runtime.MainActivityRuntime
import com.armsx2.ui.InGameOverlay
import com.armsx2.ui.InGameScreen
import com.armsx2.ui.WindowImpl

private val Gold = Color(0xFFFFC21A)
private val Olive = Color(0xFF4A5230)
private val Dark = Color(0xFF1B1D14)
private val Red = Color(0xFF9E2A14)
private val Cream = Color(0xFFF4E9C8)

@Composable
fun MsaPauseMenu() {
    var confirmExit by remember { mutableStateOf(false) }
    val slot = MainActivityRuntime.currentSaveSlot.value
    BackHandler { InGameOverlay.toggle() }
    Box(
        Modifier.fillMaxSize().background(Color(0xCC000000)).clickable(enabled = false) {},
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .width(520.dp)
                .padding(8.dp)
                .clip(CutCornerShape(20.dp))
                .background(Dark)
                .border(4.dp, Gold, CutCornerShape(20.dp))
                .verticalScroll(rememberScrollState())
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("MISSION PAUSE", color = Gold, fontSize = 26.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
            Box(
                Modifier.fillMaxWidth().height(6.dp)
                    .background(Brush.horizontalGradient(List(24) { if (it % 2 == 0) Gold else Dark })),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Plate("LANJUTKAN", R.drawable.msa_jump, Red, Modifier.weight(1f)) { InGameOverlay.toggle() }
                Plate("ATUR TOMBOL", R.drawable.msa_weapon, Olive, Modifier.weight(1f)) { InGameOverlay.editTouchLayout() }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Plate("SIMPAN", R.drawable.msa_fire, Olive, Modifier.weight(1f)) { MainActivityRuntime.instance?.saveState() }
                Plate("MUAT", R.drawable.msa_bomb, Olive, Modifier.weight(1f)) {
                    MainActivityRuntime.instance?.loadState { InGameOverlay.toggle() }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Step("<") { MainActivityRuntime.currentSaveSlot.value = (slot + 9) % 10 }
                Text("SLOT $slot", color = Cream, fontSize = 16.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.padding(horizontal = 18.dp))
                Step(">") { MainActivityRuntime.currentSaveSlot.value = (slot + 1) % 10 }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Plate("PENGATURAN", R.drawable.msa_alt_fire, Olive, Modifier.weight(1f)) {
                    WindowImpl.openInGameScreen(InGameScreen.Settings)
                }
                Plate(if (confirmExit) "YAKIN KELUAR?" else "KELUAR", null, Red, Modifier.weight(1f)) {
                    if (confirmExit) MainActivityRuntime.exitApp() else confirmExit = true
                }
            }
        }
    }
}

@Composable
private fun Plate(label: String, icon: Int?, tone: Color, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier
            .height(58.dp)
            .clip(CutCornerShape(10.dp))
            .background(tone)
            .border(2.dp, Gold, CutCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Image(painterResource(icon), contentDescription = null, modifier = Modifier.size(40.dp))
            Spacer(Modifier.width(10.dp))
        }
        Text(label, color = Cream, fontSize = 15.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
    }
}

@Composable
private fun Step(label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(40.dp).clip(CutCornerShape(8.dp)).background(Olive).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = Gold, fontSize = 20.sp, fontWeight = FontWeight.Black)
    }
}
