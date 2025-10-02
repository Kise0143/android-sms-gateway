package com.ecoscan

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.ecoscan.analysis.ImageClassifier
import com.ecoscan.db.DbHelper
import com.ecoscan.model.Category
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
	override fun onCreate(savedInstanceState: Bundle?) {
		super.onCreate(savedInstanceState)
		setContent { EcoScanApp() }
	}
}

@Composable
fun EcoScanApp() {
	var screen by remember { mutableStateOf("splash") }
	var result by remember { mutableStateOf<Pair<Uri, Category>?>(null) }

	Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFF101314)) {
		when (screen) {
			"splash" -> SplashScreen { screen = "home" }
			"home" -> HomeScreen(
				onAbout = { screen = "about" },
				onScanDone = { uri, cat ->
					result = uri to cat
					screen = "result"
				}
			)
			"about" -> AboutScreen { screen = "home" }
			"result" -> ResultScreen(result = result!!, onBackHome = { screen = "home" })
		}
	}
}

@Composable
private fun SplashScreen(onContinue: () -> Unit) {
	LaunchedEffect(Unit) {
		kotlinx.coroutines.delay(900)
		onContinue()
	}
	Box(Modifier.fillMaxSize().background(Color(0xFF101314))) {
		Column(
			Modifier.fillMaxSize().padding(24.dp),
			horizontalAlignment = Alignment.CenterHorizontally,
			verticalArrangement = Arrangement.Center
		) {
			Text(
				text = "ECOSCAN: WASTE CLASSIFICATION APP",
				color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold,
				lineHeight = 26.sp
			)
			Spacer(Modifier.height(8.dp))
			Text("USING IMAGE RECOGNITION.", color = Color(0xFFFFD54F), fontSize = 16.sp)
		}
	}
}

@Composable
private fun HomeScreen(onAbout: () -> Unit, onScanDone: (Uri, Category) -> Unit) {
	val context = androidx.compose.ui.platform.LocalContext.current
	var pickedUri by remember { mutableStateOf<Uri?>(null) }

	val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
		if (uri != null) pickedUri = uri
	}

	val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
		if (granted) {
			picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
		}
	}

	LaunchedEffect(pickedUri) {
		val uri = pickedUri ?: return@LaunchedEffect
		val category = withContext(Dispatchers.Default) { ImageClassifier.classify(context, uri) }
		onScanDone(uri, category)
	}

	Column(
		Modifier.fillMaxSize().padding(24.dp),
		horizontalAlignment = Alignment.CenterHorizontally,
		verticalArrangement = Arrangement.Center
	) {
		Text("ECOSCAN", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
		Spacer(Modifier.height(24.dp))
		Button(
			onClick = {
				val needsPermission = if (Build.VERSION.SDK_INT >= 33) {
					ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_IMAGES) != PackageManager.PERMISSION_GRANTED
				} else {
					ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
				}
				if (needsPermission) {
					val perm = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_IMAGES else Manifest.permission.READ_EXTERNAL_STORAGE
					permissionLauncher.launch(perm)
				} else {
					picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
				}
			},
			colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0B7A4B)),
			modifier = Modifier.fillMaxWidth()
		) { Text("Scan Photo", color = Color.White) }

		Spacer(Modifier.height(12.dp))

		OutlinedButton(
			onClick = onAbout,
			modifier = Modifier.fillMaxWidth(),
			colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFFFD54F))
		) { Text("About App") }
	}
}

@Composable
private fun AboutScreen(onBack: () -> Unit) {
	Column(
		Modifier.fillMaxSize().padding(24.dp),
		verticalArrangement = Arrangement.SpaceBetween
	) {
		Column {
			Text("About ECOSCAN", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
			Spacer(Modifier.height(8.dp))
			Text(
				"Offline waste classification demo using simple on-device image analysis and an SQLite description database.",
				color = Color(0xFFDADFE3)
			)
		}
		Button(
			onClick = onBack,
			colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0B7A4B)),
			modifier = Modifier.fillMaxWidth()
		) { Text("Back to Home", color = Color.White) }
	}
}

@Composable
private fun ResultScreen(result: Pair<Uri, Category>, onBackHome: () -> Unit) {
	val (uri, category) = result
	val context = androidx.compose.ui.platform.LocalContext.current
	val db = remember { DbHelper(context) }
	val description = remember(category) {
		db.getDescriptionFor(
			when (category) {
				Category.Recyclable -> "Recyclable"
				Category.Biodegradable -> "Biodegradable"
				Category.Hazardous -> "Hazardous"
				else -> "Unclassified / Mixed"
			}
		) ?: "No description found."
	}

	Box(Modifier.fillMaxSize()) {
        AsyncImage(
			model = uri,
			contentDescription = null,
			modifier = Modifier.fillMaxSize().alpha(0.4f),
            contentScale = ContentScale.Crop
		)
		Column(
			Modifier.fillMaxSize().padding(24.dp),
			horizontalAlignment = Alignment.CenterHorizontally,
			verticalArrangement = Arrangement.Center
		) {
			Card(
				Modifier.fillMaxWidth(),
				shape = RoundedCornerShape(16.dp),
				colors = CardDefaults.cardColors(containerColor = Color.White)
			) {
				Column(Modifier.padding(16.dp)) {
					Text(
						text = when (category) {
							Category.Recyclable -> "Recyclable"
							Category.Biodegradable -> "Biodegradable"
							Category.Hazardous -> "Hazardous"
							Category.Unclassified -> "Unclassified / Mixed"
						},
						color = Color(0xFF0B7A4B), fontSize = 18.sp, fontWeight = FontWeight.SemiBold
					)
					Spacer(Modifier.height(8.dp))
					Text(text = description, color = Color(0xFF101314))
				}
			}
			Spacer(Modifier.height(16.dp))
			Button(
				onClick = onBackHome,
				colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0B7A4B)),
				modifier = Modifier.fillMaxWidth()
			) { Text("Back to Home", color = Color.White) }
		}
	}
}

