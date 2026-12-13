package com.rasel.RasFocus.selfcontrol.superfast

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * Super Fast tile ট্যাপ করলে এই dialog আসে — ৩টি option:
 *  ① Super Fast (Normal display)
 *  ② Super Fast + Grayscale display
 *  ③ Ultra Super Fast (Sync/Haptic বন্ধ, Fast DNS, Screen timeout, Cache clear)
 */
class SuperFastModeActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            SuperFastDialog(onDismiss = { finish() })
        }
    }
}

@Composable
private fun SuperFastDialog(onDismiss: () -> Unit) {
    val ctx = LocalContext.current

    fun start(mode: SuperFastManager.Mode) {
        val ok = SuperFastManager.activate(ctx.applicationContext, mode)
        if (!ok) {
            Toast.makeText(
                ctx,
                "Permission নেই। ADB দিয়ে দিন:\nadb shell pm grant com.rasel.RasFocus android.permission.WRITE_SECURE_SETTINGS",
                Toast.LENGTH_LONG
            ).show()
        }
        onDismiss()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xFF1A1A2E))
                .padding(20.dp)
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("🚀 Super Fast", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text("কোন mode এ চালু করবেন?", color = Color(0xFFAAAAAA), fontSize = 13.sp)
                Spacer(Modifier.height(16.dp))

                ModeCard(
                    emoji = "⚡",
                    title = "Super Fast",
                    subtitle = "সব animation বন্ধ + background apps বন্ধ + Battery Saver (রঙ যেমন আছে তেমন)",
                    borderColor = Color(0xFF4CAF50)
                ) { start(SuperFastManager.Mode.NORMAL) }

                Spacer(Modifier.height(10.dp))

                ModeCard(
                    emoji = "🌑",
                    title = "Super Fast + Grayscale",
                    subtitle = "উপরের সব + পুরো ডিসপ্লে সাদা-কালো",
                    borderColor = Color(0xFF9E9E9E)
                ) { start(SuperFastManager.Mode.GRAYSCALE) }

                Spacer(Modifier.height(10.dp))

                ModeCard(
                    emoji = "🔥",
                    title = "আলট্রা সুপারফাস্ট",
                    subtitle = "Super Fast + Sync বন্ধ, Haptic বন্ধ, Fast DNS, Screen timeout ১৫ সেকেন্ড, Cache মুছে ফেলা",
                    borderColor = Color(0xFFFF5722)
                ) { start(SuperFastManager.Mode.ULTRA) }

                Spacer(Modifier.height(14.dp))
                Text(
                    "বন্ধ করতে আবার tile এ ট্যাপ করুন",
                    color = Color(0xFF777777), fontSize = 11.sp
                )
            }
        }
    }
}

@Composable
private fun ModeCard(
    emoji: String,
    title: String,
    subtitle: String,
    borderColor: Color,
    onClick: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .border(1.5.dp, borderColor, RoundedCornerShape(14.dp))
            .background(Color(0xFF22223B))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(emoji, fontSize = 24.sp)
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, color = Color(0xFFAAAAAA), fontSize = 12.sp)
        }
    }
}
