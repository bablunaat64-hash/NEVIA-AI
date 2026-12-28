package com.rupnath.nevia

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException

private val GoodGreen = Color(0xFF12805C)
private val GoodBack = Color(0xFFE3F7EE)

private fun toBitmap(drawable: Drawable): Bitmap {
    val bitmap = Bitmap.createBitmap(144, 144, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bitmap)
    drawable.setBounds(0, 0, 144, 144)
    drawable.draw(canvas)
    return bitmap
}

@Composable
fun ConnectedScreen(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current

    // बदलाव के बाद screen दोबारा पढ़ने के लिए
    var version by remember { mutableIntStateOf(0) }
    var message by remember { mutableStateOf("") }
    var waiting by rememberSaveable { mutableStateOf("") }
    var showProfile by remember { mutableStateOf(false) }
    var offService by remember { mutableStateOf<NeviaService?>(null) }

    val email = remember(version) { NeviaGoogle.email(context) }
    val photo = remember(version) { NeviaGoogle.photo(context)?.asImageBitmap() }

    fun done(service: NeviaService, result: AuthorizationResult) {
        val token = result.accessToken
        if (token == null) {
            message = "अनुमति नहीं मिली"
            return
        }
        // user ने कोई अनुमति छोड़ दी हो तो जुड़ा हुआ नहीं मानते
        if (result.grantedScopes.none { it.endsWith("/" + service.scope) }) {
            message = "${service.title} की अनुमति पर tick नहीं लगाया गया"
            return
        }
        message = "जोड़ रही हूँ..."
        NeviaGoogle.finish(context, service, token) {
            message = "${service.title} जुड़ गया"
            version++
        }
    }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val service = NeviaService.values().firstOrNull { it.name == waiting }
        waiting = ""
        if (service != null) {
            try {
                val data = result.data
                if (result.resultCode != Activity.RESULT_OK && data == null) {
                    message = "अनुमति रद्द हो गई"
                } else {
                    done(
                        service,
                        Identity.getAuthorizationClient(context)
                            .getAuthorizationResultFromIntent(data)
                    )
                }
            } catch (e: ApiException) {
                message = "अनुमति नहीं मिली (code ${e.statusCode})"
            }
        }
    }

    fun connect(service: NeviaService) {
        message = ""
        Identity.getAuthorizationClient(context)
            .authorize(NeviaGoogle.request(context, service))
            .addOnSuccessListener { result ->
                val pending = result.pendingIntent
                if (result.hasResolution() && pending != null) {
                    waiting = service.name
                    launcher.launch(IntentSenderRequest.Builder(pending.intentSender).build())
                } else {
                    done(service, result)
                }
            }
            .addOnFailureListener {
                val code = (it as? ApiException)?.statusCode
                message = "Google से जुड़ नहीं पाई" + (code?.let { c -> " (code $c)" } ?: "")
            }
    }

    Column(
        Modifier
            .fillMaxSize()
            .neviaBackground()
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp)
    ) {
        Spacer(Modifier.height(6.dp))
        // ऊपर: वापस, नाम, और कोने में profile
        Box(Modifier.fillMaxWidth().height(58.dp)) {
            RoundButton(Icons.AutoMirrored.Rounded.ArrowBack, "वापस", onBack)
            Text(
                "Connected Services",
                color = Plum,
                fontSize = 21.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.align(Alignment.Center)
            )
            Box(
                Modifier
                    .align(Alignment.CenterEnd)
                    .size(50.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(2.dp, DeepPink, CircleShape)
                    .clickable { showProfile = true },
                contentAlignment = Alignment.Center
            ) {
                if (photo != null) {
                    Image(
                        photo,
                        "Profile",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().clip(CircleShape)
                    )
                } else {
                    Icon(Icons.Rounded.Person, "Profile", tint = DeepPink, modifier = Modifier.size(30.dp))
                }
            }
        }
        if (message.isNotEmpty()) {
            Text(
                message,
                color = Plum,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
            )
        }
        Spacer(Modifier.height(20.dp))

        NeviaService.values().toList().chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEach { service ->
                    val connected = remember(version) { NeviaGoogle.connected(context, service) }
                    ServiceCard(service, connected, Modifier.weight(1f)) {
                        when {
                            !service.ready -> message = "${service.title} जल्द आएगा"
                            connected -> offService = service
                            else -> connect(service)
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
        Spacer(Modifier.height(16.dp))
    }

    offService?.let { service ->
        AlertDialog(
            onDismissRequest = { offService = null },
            title = { Text(service.title) },
            text = { Text("NEVIA में इसे बंद करें?") },
            confirmButton = {
                TextButton(onClick = {
                    NeviaGoogle.turnOff(context, service)
                    offService = null
                    version++
                }) { Text("बंद करें") }
            },
            dismissButton = { TextButton(onClick = { offService = null }) { Text("रहने दें") } }
        )
    }

    if (showProfile) {
        AlertDialog(
            onDismissRequest = { showProfile = false },
            title = { Text("Google Account") },
            text = { Text(email ?: "अभी कोई account नहीं जुड़ा। किसी card पर Connect दबाइए।") },
            confirmButton = {
                TextButton(onClick = { showProfile = false }) { Text("ठीक है") }
            },
            dismissButton = {
                if (email != null) {
                    TextButton(onClick = {
                        showProfile = false
                        NeviaGoogle.disconnect(context) { ok ->
                            message = if (ok) "Google account हटा दिया"
                            else "हटा नहीं पाई, internet check करके दोबारा कीजिए"
                            version++
                        }
                    }) { Text("Disconnect") }
                }
            }
        )
    }
}

@Composable
private fun ServiceCard(
    service: NeviaService,
    connected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val icon = remember(service) {
        NeviaGoogle.appIcon(context, service)?.let { toBitmap(it).asImageBitmap() }
    }
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier
            .shadow(6.dp, shape, ambientColor = DeepPink, spotColor = DeepPink)
            .clip(shape)
            .background(Color.White)
            .border(1.5.dp, SoftPink, shape)
            .clickable(onClick = onClick)
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (icon != null) {
            Image(icon, null, Modifier.size(40.dp))
        } else {
            Icon(Icons.Rounded.Link, null, tint = DeepPink, modifier = Modifier.size(40.dp))
        }
        Spacer(Modifier.height(8.dp))
        Text(
            service.title,
            color = Plum,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
        Text(
            service.about,
            color = SoftText,
            fontSize = 11.sp,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
        Spacer(Modifier.height(10.dp))
        val label = when {
            !service.ready -> "जल्द"
            connected -> "● Connected"
            else -> "Connect"
        }
        Text(
            label,
            color = when {
                !service.ready -> SoftText
                connected -> GoodGreen
                else -> Color.White
            },
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .clip(CircleShape)
                .background(
                    when {
                        !service.ready -> SoftPink
                        connected -> GoodBack
                        else -> DeepPink
                    }
                )
                .padding(horizontal = 18.dp, vertical = 6.dp)
        )
    }
}
