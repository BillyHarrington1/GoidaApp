package com.example.mobileide

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Help
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.navigation.NavController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import java.util.Calendar
import java.util.UUID
import kotlin.math.roundToInt

// ---------------- Navigation Routes ----------------
object AppRoutes {
    const val SPLASH = "splash"
    const val LOGIN = "login"
    const val MAIN = "main"
    const val ACCOUNT = "account"
    const val PAYMENT = "payment"
    const val SETTINGS = "settings"
    const val HELP = "help"
}

// ---------------- Data models ----------------
enum class UiType {
    BUTTON, LABEL, CARD, TEXT_INPUT, IMAGE, SWITCH, SLIDER, CHECKBOX, RADIO_BUTTON,
    PROGRESS_BAR, DROPDOWN, DATE_PICKER, DIVIDER, TIME_PICKER, NUMBER_STEPPER, AVATAR, ICON
}

data class UiElement(
    val id: String = UUID.randomUUID().toString(),
    val type: UiType,
    var offsetX: Float = 0f,
    var offsetY: Float = 0f,
    var text: String = "Элемент",
    var checked: Boolean = false,
    var value: Float = 50f,
    var scale: Float = 1f,
    var opacity: Float = 1f,
    var rotation: Float = 0f,
    var isLocked: Boolean = false,
    var tintColor: Color = Color.Unspecified,
    var cornerRadius: Float = 8f,
    val imageUri: String? = null
)

enum class UserPlan(val displayName: String, val price: Int, val description: String) {
    POOR("Нищий", 0, "Базовый функционал. Лимит 10 элементов. Нет экспорта APK."),
    WORKER("Работяга", 5000, "5000₽/мес. Безлимит элементов. Экспорт APK. Облачное сохранение."),
    ELEPHANT("Наш слон", 20000, "20000₽/мес. Все функции Figma. Золотой статус. Приоритетная поддержка.")
}

// ---------------- Global State (Persistence) ----------------
object GlobalState {
    var userName by mutableStateOf("Пользователь")
    var userPhone by mutableStateOf("")
    var userEmail by mutableStateOf("")
    var userAvatarUri by mutableStateOf<String?>(null)
    var userPlan by mutableStateOf(UserPlan.POOR)
    var isDarkTheme by mutableStateOf(true)
    var savedProject = mutableStateListOf<UiElement>()
    
    const val DEFAULT_AVATAR = "https://api.dicebear.com/7.x/pixel-art/svg?seed=Felix"

    // Settings
    var gridSize by mutableFloatStateOf(25f)
    var dragSpeed by mutableFloatStateOf(1.0f)
    var gridOpacity by mutableFloatStateOf(0.15f)
    var toolboxOnRight by mutableStateOf(false)
    var animationsEnabled by mutableStateOf(true)
    var hapticEnabled by mutableStateOf(true)
    var developerMode by mutableStateOf(false)
    var language by mutableStateOf("Русский")
    var snapToGrid by mutableStateOf(true)

    fun saveToPrefs(context: Context) {
        val prefs = context.getSharedPreferences("mobile_ide_prefs", Context.MODE_PRIVATE)
        val editor = prefs.edit()
        editor.putString("userName", userName)
        editor.putString("userPhone", userPhone)
        editor.putString("userEmail", userEmail)
        editor.putString("userAvatarUri", userAvatarUri)
        editor.putString("userPlan", userPlan.name)
        editor.putBoolean("isDarkTheme", isDarkTheme)
        editor.putFloat("gridSize", gridSize)
        editor.putFloat("dragSpeed", dragSpeed)
        editor.putFloat("gridOpacity", gridOpacity)
        editor.putBoolean("toolboxOnRight", toolboxOnRight)
        editor.putString("language", language)
        editor.putBoolean("snapToGrid", snapToGrid)
        
        val elementsStr = savedProject.joinToString(";") { el ->
            "${el.id}|${el.type.name}|${el.offsetX}|${el.offsetY}|${el.text}|${el.checked}|${el.value}|${el.scale}|${el.imageUri ?: ""}|${el.opacity}|${el.isLocked}|${el.cornerRadius}|${el.rotation}|${if(el.tintColor == Color.Unspecified) 0 else el.tintColor.toArgb()}"
        }
        editor.putString("projectElements", elementsStr)
        editor.apply()
    }

    fun loadFromPrefs(context: Context) {
        val prefs = context.getSharedPreferences("mobile_ide_prefs", Context.MODE_PRIVATE)
        userName = prefs.getString("userName", "Пользователь") ?: "Пользователь"
        userPhone = prefs.getString("userPhone", "") ?: ""
        userEmail = prefs.getString("userEmail", "") ?: ""
        userAvatarUri = prefs.getString("userAvatarUri", DEFAULT_AVATAR)
        try {
            userPlan = UserPlan.valueOf(prefs.getString("userPlan", UserPlan.POOR.name) ?: UserPlan.POOR.name)
        } catch (e: Exception) { userPlan = UserPlan.POOR }
        isDarkTheme = prefs.getBoolean("isDarkTheme", true)
        gridSize = prefs.getFloat("gridSize", 25f)
        dragSpeed = prefs.getFloat("dragSpeed", 1.0f)
        gridOpacity = prefs.getFloat("gridOpacity", 0.15f)
        toolboxOnRight = prefs.getBoolean("toolboxOnRight", false)
        language = prefs.getString("language", "Русский") ?: "Русский"
        snapToGrid = prefs.getBoolean("snapToGrid", true)
        
        val elementsStr = prefs.getString("projectElements", "") ?: ""
        if (elementsStr.isNotEmpty()) {
            savedProject.clear()
            elementsStr.split(";").forEach { part ->
                val fields = part.split("|")
                if (fields.size >= 9) {
                    try {
                        val colorArgb = if (fields.size > 13) fields[13].toInt() else 0
                        savedProject.add(UiElement(
                            id = fields[0], type = UiType.valueOf(fields[1]),
                            offsetX = fields[2].toFloat(), offsetY = fields[3].toFloat(),
                            text = fields[4], checked = fields[5].toBoolean(),
                            value = fields[6].toFloat(), scale = fields[7].toFloat(),
                            imageUri = fields[8].ifEmpty { null },
                            opacity = if (fields.size > 9) fields[9].toFloat() else 1f,
                            isLocked = if (fields.size > 10) fields[10].toBoolean() else false,
                            cornerRadius = if (fields.size > 11) fields[11].toFloat() else 8f,
                            rotation = if (fields.size > 12) fields[12].toFloat() else 0f,
                            tintColor = if (colorArgb == 0) Color.Unspecified else Color(colorArgb)
                        ))
                    } catch (e: Exception) {}
                }
            }
        }
    }

    fun resetProgress(context: Context) {
        val prefs = context.getSharedPreferences("mobile_ide_prefs", Context.MODE_PRIVATE)
        prefs.edit().clear().apply()
        savedProject.clear()
        userName = "Пользователь"
        userPhone = ""
        userEmail = ""
        userAvatarUri = DEFAULT_AVATAR
        userPlan = UserPlan.POOR
        isDarkTheme = true
        gridSize = 25f
        dragSpeed = 1.0f
        gridOpacity = 0.15f
        toolboxOnRight = false
        language = "Русский"
        snapToGrid = true
    }
}

// ---------------- Visual Transformations ----------------

class SafeOffsetMapping(val outLength: Int, val rawLength: Int, val format: (Int) -> Int, val unformat: (Int) -> Int) : OffsetMapping {
    override fun originalToTransformed(offset: Int): Int = format(offset.coerceIn(0, rawLength)).coerceIn(0, outLength)
    override fun transformedToOriginal(offset: Int): Int = unformat(offset.coerceIn(0, outLength)).coerceIn(0, rawLength)
}

class PhoneVisualTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text.filter { it.isDigit() }.take(11)
        val out = StringBuilder()
        if (raw.isNotEmpty()) out.append("+")
        for (i in raw.indices) {
            out.append(raw[i])
            if (i == 0 || i == 3 || i == 6 || i == 8) if (i < raw.length - 1) out.append(" ")
        }
        val mapping = SafeOffsetMapping(out.length, raw.length, 
            { off -> if (off == 0) 0 else { var b = 1; if (off > 1) b++; if (off > 4) b++; if (off > 7) b++; if (off > 9) b++; off + b } },
            { off -> if (off <= 1) 0 else { var b = 1; if (off > 2) b++; if (off > 6) b++; if (off > 10) b++; if (off > 13) b++; off - b } }
        )
        return TransformedText(AnnotatedString(out.toString()), mapping)
    }
}

class CardVisualTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val out = StringBuilder()
        for (i in text.text.indices) {
            out.append(text.text[i])
            if (i % 4 == 3 && i < 15 && i < text.text.length - 1) out.append(" ")
        }
        val mapping = SafeOffsetMapping(out.length, text.text.length,
            { off -> off + if (off > 0) (off - 1) / 4 else 0 },
            { off -> off - off / 5 }
        )
        return TransformedText(AnnotatedString(out.toString()), mapping)
    }
}

class DateVisualTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val out = StringBuilder()
        for (i in text.text.indices) {
            out.append(text.text[i])
            if (i == 1 && text.text.length > 2) out.append("/")
        }
        val mapping = SafeOffsetMapping(out.length, text.text.length,
            { off -> if (off <= 2) off else off + 1 },
            { off -> if (off <= 2) off else off - 1 }
        )
        return TransformedText(AnnotatedString(out.toString()), mapping)
    }
}

// ---------------- Activity ----------------
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        GlobalState.loadFromPrefs(this)
        setContent {
            val isElephant = GlobalState.userPlan == UserPlan.ELEPHANT
            val colorScheme = if (GlobalState.isDarkTheme) {
                darkColorScheme(background = Color(0xFF121212), primary = if (isElephant) Color(0xFFFFD700) else Color(0xFFBB86FC), secondary = if (isElephant) Color(0xFFFFC107) else Color(0xFF03DAC6))
            } else {
                lightColorScheme(background = if (isElephant) Color(0xFFFFF9E6) else Color(0xFFF5F5F5), primary = if (isElephant) Color(0xFFB8860B) else Color(0xFF6750A4))
            }
            MaterialTheme(colorScheme = colorScheme) {
                Surface(color = MaterialTheme.colorScheme.background) { AppNavigation() }
            }
        }
    }
}

@Composable
fun AppNavigation() {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = AppRoutes.SPLASH) {
        composable(AppRoutes.SPLASH) { SplashScreen(navController) }
        composable(AppRoutes.LOGIN) { LoginScreen(navController) }
        composable(AppRoutes.MAIN) { MobileIDEApp(navController) }
        composable(AppRoutes.ACCOUNT) { AccountScreen() }
        composable(AppRoutes.PAYMENT) { PaymentScreen() }
        composable(AppRoutes.SETTINGS) { SettingsScreen(navController) }
        composable(AppRoutes.HELP) { HelpScreen() }
    }
}

@Composable
fun SplashScreen(navController: NavController) {
    LaunchedEffect(Unit) { delay(1200); navController.navigate(AppRoutes.LOGIN) { popUpTo(AppRoutes.SPLASH) { inclusive = true } } }
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Image(painterResource(id = R.drawable.logo), null, Modifier.size(150.dp).clip(RoundedCornerShape(24.dp)))
            Spacer(Modifier.height(24.dp))
            Text("GoidaApp", fontSize = 40.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
        }
    }
}

@Composable
fun LoginScreen(navController: NavController) {
    var phoneInput by remember { mutableStateOf("") }
    var emailInput by remember { mutableStateOf("") }
    var loginTab by remember { mutableIntStateOf(0) }
    val context = LocalContext.current

    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Вход", fontSize = 32.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(24.dp))
        Button({ 
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.gosuslugi.ru"))
            context.startActivity(intent)
        }, Modifier.fillMaxWidth().height(56.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0D47A1))) { Text("Войти через Госуслуги", color = Color.White) }
        Spacer(Modifier.height(24.dp))
        TabRow(selectedTabIndex = loginTab, containerColor = Color.Transparent) {
            Tab(loginTab == 0, { loginTab = 0 }) { Text("Телефон", Modifier.padding(12.dp)) }
            Tab(loginTab == 1, { loginTab = 1 }) { Text("Почта", Modifier.padding(12.dp)) }
        }
        Spacer(Modifier.height(24.dp))
        if (loginTab == 0) {
            OutlinedTextField(phoneInput, { if (it.length <= 11) phoneInput = it.filter { c -> c.isDigit() } }, label = { Text("Номер телефона") }, modifier = Modifier.fillMaxWidth(), visualTransformation = PhoneVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
        } else {
            OutlinedTextField(emailInput, { emailInput = it }, label = { Text("Email") }, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email))
        }
        Spacer(Modifier.height(32.dp))
        Button({ 
            if (loginTab == 0) GlobalState.userPhone = phoneInput else GlobalState.userEmail = emailInput
            GlobalState.saveToPrefs(context); navController.navigate(AppRoutes.MAIN) 
        }, Modifier.fillMaxWidth().height(56.dp), enabled = if (loginTab == 0) phoneInput.length >= 10 else emailInput.contains("@")) { Text("Войти") }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun MobileIDEApp(navController: NavController) {
    val elements = GlobalState.savedProject
    var canvasWidth by remember { mutableIntStateOf(0) }
    var canvasHeight by remember { mutableIntStateOf(0) }
    var selectedElementId by remember { mutableStateOf<String?>(null) }
    var imageElId by remember { mutableStateOf<String?>(null) }
    var isToolboxVisible by remember { mutableStateOf(true) }
    var workspaceScale by remember { mutableFloatStateOf(1f) }
    var workspaceOffset by remember { mutableStateOf(Offset.Zero) }
    val context = LocalContext.current
    
    val exportLauncher = rememberLauncherForActivityResult(contract = ActivityResultContracts.CreateDocument("application/vnd.android.package-archive")) { uri -> uri?.let { Toast.makeText(context, "APK сохранен!", Toast.LENGTH_SHORT).show() } }
    val imagePicker = rememberLauncherForActivityResult(contract = ActivityResultContracts.PickVisualMedia()) { uri -> uri?.let { u -> elements.indexOfFirst { it.id == imageElId }.takeIf { it != -1 }?.let { elements[it] = elements[it].copy(imageUri = u.toString()) } } }

    val names = mapOf(UiType.BUTTON to "Кнопка", UiType.LABEL to "Текст", UiType.TEXT_INPUT to "Ввод", UiType.IMAGE to "Фото", UiType.SWITCH to "Перекл.", UiType.AVATAR to "Аватар", UiType.DATE_PICKER to "Дата", UiType.TIME_PICKER to "Время", UiType.NUMBER_STEPPER to "Счетчик", UiType.SLIDER to "Слайдер", UiType.CHECKBOX to "Чек")

    Scaffold(bottomBar = { BottomActionBar(navController) }) { innerPadding ->
        Box(Modifier.fillMaxSize().padding(innerPadding).background(MaterialTheme.colorScheme.background)) {
            DotGridBackground(workspaceOffset, workspaceScale)
            Box(Modifier.fillMaxSize().onSizeChanged { canvasWidth = it.width; canvasHeight = it.height }
                .pointerInput(Unit) { detectTransformGestures { _, pan, zoom, _ -> workspaceScale = (workspaceScale * zoom).coerceIn(0.1f, 10f); workspaceOffset += pan } }
                .pointerInput(Unit) { detectTapGestures(onTap = { selectedElementId = null }) }) {
                Box(Modifier.fillMaxSize().graphicsLayer(scaleX = workspaceScale, scaleY = workspaceScale, translationX = workspaceOffset.x, translationY = workspaceOffset.y)) {
                    elements.forEach { element ->
                        key(element.id) {
                            DraggableElement(element, element.id == selectedElementId, workspaceScale, { updated -> val index = elements.indexOfFirst { it.id == updated.id }; if (index != -1) elements[index] = updated }, { selectedElementId = it }, { if (it.type == UiType.IMAGE || it.type == UiType.AVATAR) { imageElId = it.id; imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) } })
                        }
                    }
                }
            }
            
            val toolboxAlign = if (GlobalState.toolboxOnRight) Alignment.CenterEnd else Alignment.CenterStart
            val fabAlign = if (GlobalState.toolboxOnRight) Alignment.TopStart else Alignment.TopEnd

            AnimatedVisibility(visible = isToolboxVisible, modifier = Modifier.align(toolboxAlign)) {
                ToolboxPanel(modifier = Modifier.fillMaxHeight().width(95.dp).shadow(8.dp), onAdd = { type ->
                    val newEl = UiElement(
                        type = type,
                        offsetX = (-workspaceOffset.x + canvasWidth / 2f) / workspaceScale - 75f,
                        offsetY = (-workspaceOffset.y + canvasHeight / 2f) / workspaceScale - 50f,
                        text = names[type] ?: "Элемент"
                    )
                    elements.add(newEl)
                    selectedElementId = newEl.id
                }, names = names)
            }

            Column(modifier = Modifier.align(fabAlign).padding(16.dp)) {
                SmallFloatingActionButton(onClick = { GlobalState.saveToPrefs(context); Toast.makeText(context, "Проект сохранен!", Toast.LENGTH_SHORT).show() }, containerColor = Color(0xFF4CAF50)) { Icon(Icons.Filled.Save, null) }
                Spacer(Modifier.height(12.dp)); SmallFloatingActionButton(onClick = { exportLauncher.launch("App_Design.apk") }, containerColor = Color(0xFF2196F3)) { Icon(Icons.Filled.AppShortcut, null) }
                Spacer(Modifier.height(12.dp)); SmallFloatingActionButton(onClick = { isToolboxVisible = !isToolboxVisible }, containerColor = MaterialTheme.colorScheme.secondary) { Icon(if (isToolboxVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, null) }
            }
            
            // Figma-style Property Inspector
            if (selectedElementId != null) {
                val el = elements.find { it.id == selectedElementId }
                if (el != null) {
                    PropertyInspector(
                        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp),
                        element = el,
                        onUpdate = { updated -> val idx = elements.indexOfFirst { it.id == updated.id }; if (idx != -1) elements[idx] = updated },
                        onDuplicate = { elements.add(it.copy(id = UUID.randomUUID().toString(), offsetX = it.offsetX + 20, offsetY = it.offsetY + 20)) },
                        onDelete = { elements.removeAll { it.id == selectedElementId }; selectedElementId = null },
                        onBringToFront = { elements.remove(el); elements.add(el) }
                    )
                }
            }
        }
    }
}

@Composable
fun PropertyInspector(modifier: Modifier, element: UiElement, onUpdate: (UiElement) -> Unit, onDuplicate: (UiElement) -> Unit, onDelete: () -> Unit, onBringToFront: () -> Unit) {
    Card(modifier = modifier.fillMaxWidth(0.95f), elevation = CardDefaults.cardElevation(12.dp), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(element.type.name, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onBringToFront, modifier = Modifier.size(24.dp)) { Icon(Icons.Filled.Layers, "Bring to Front", Modifier.size(16.dp)) }
                IconButton(onClick = { onDuplicate(element) }, modifier = Modifier.size(24.dp)) { Icon(Icons.Filled.ContentCopy, "Duplicate", Modifier.size(16.dp)) }
                IconButton(onClick = { onUpdate(element.copy(isLocked = !element.isLocked)) }, modifier = Modifier.size(24.dp)) { Icon(if (element.isLocked) Icons.Filled.Lock else Icons.Filled.LockOpen, "Lock", Modifier.size(16.dp)) }
                IconButton(onClick = onDelete, modifier = Modifier.size(24.dp)) { Icon(Icons.Filled.Delete, "Delete", Modifier.size(16.dp), tint = Color.Red) }
            }
            HorizontalDivider(Modifier.padding(vertical = 4.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column(Modifier.weight(1f)) {
                    Text("Opacity: ${(element.opacity * 100).toInt()}%", fontSize = 10.sp)
                    Slider(element.opacity, { onUpdate(element.copy(opacity = it)) }, valueRange = 0.1f..1f)
                }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text("Radius: ${element.cornerRadius.toInt()}", fontSize = 10.sp)
                    Slider(element.cornerRadius, { onUpdate(element.copy(cornerRadius = it)) }, valueRange = 0f..100f)
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Rotation", fontSize = 10.sp, modifier = Modifier.width(60.dp))
                Slider(element.rotation, { onUpdate(element.copy(rotation = it)) }, valueRange = 0f..360f, modifier = Modifier.weight(1f))
            }
            // Color Presets
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                val colors = listOf(Color.Unspecified, Color.Red, Color.Green, Color.Blue, Color.Yellow, Color.Cyan, Color.Magenta)
                colors.forEach { color ->
                    Box(Modifier.size(20.dp).clip(CircleShape).background(if(color == Color.Unspecified) Color.LightGray else color).border(if(element.tintColor == color) 2.dp else 0.dp, Color.Black, CircleShape).clickable { onUpdate(element.copy(tintColor = color)) })
                }
            }
        }
    }
}

@Composable
fun DraggableElement(element: UiElement, isSelected: Boolean, workspaceScale: Float, onUpdate: (UiElement) -> Unit, onSelect: (String) -> Unit, onDoubleClick: (UiElement) -> Unit) {
    var isEditing by remember { mutableStateOf(false) }
    val currentElementState = rememberUpdatedState(element)

    Box(Modifier.offset { IntOffset(element.offsetX.roundToInt(), element.offsetY.roundToInt()) }
        .graphicsLayer(scaleX = element.scale, scaleY = element.scale, rotationZ = element.rotation, alpha = element.opacity)
        .pointerInput(element.id, isEditing, element.isLocked) { 
            if (!isEditing && !element.isLocked) {
                detectTransformGestures { _, pan, zoom, _ ->
                    onSelect(element.id)
                    var nextX = currentElementState.value.offsetX + (pan.x / workspaceScale) * GlobalState.dragSpeed
                    var nextY = currentElementState.value.offsetY + (pan.y / workspaceScale) * GlobalState.dragSpeed
                    if (GlobalState.snapToGrid) {
                        nextX = (nextX / GlobalState.gridSize).roundToInt() * GlobalState.gridSize
                        nextY = (nextY / GlobalState.gridSize).roundToInt() * GlobalState.gridSize
                    }
                    onUpdate(currentElementState.value.copy(
                        offsetX = nextX,
                        offsetY = nextY,
                        scale = (currentElementState.value.scale * zoom).coerceIn(0.5f, 5f)
                    ))
                }
            }
        }
        .pointerInput(element.id) { detectTapGestures(onTap = { onSelect(element.id) }, onDoubleTap = { onDoubleClick(element) }) }
        .padding(8.dp)
        .border(if (isSelected) 2.dp else 0.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(element.cornerRadius.dp))
        .shadow(if (isSelected) 4.dp else 0.dp, RoundedCornerShape(element.cornerRadius.dp))
        .clip(RoundedCornerShape(element.cornerRadius.dp))
    ) {
        val colorModifier = if (element.tintColor != Color.Unspecified) Modifier.background(element.tintColor.copy(alpha = 0.3f)) else Modifier
        Box(colorModifier.padding(4.dp)) {
            when (element.type) {
                UiType.BUTTON -> StyledButton(element, onUpdate) { isEditing = it }
                UiType.LABEL -> StyledLabel(element, onUpdate) { isEditing = it }
                UiType.TEXT_INPUT -> StyledTextField(element, onUpdate) { isEditing = it }
                UiType.IMAGE -> StyledImage(element)
                UiType.SWITCH -> Row(verticalAlignment = Alignment.CenterVertically) { Text(element.text); Spacer(Modifier.width(8.dp)); Switch(element.checked, { onUpdate(element.copy(checked = it)) }) }
                UiType.DATE_PICKER -> StyledDatePicker(element, onUpdate)
                UiType.TIME_PICKER -> StyledTimePicker(element, onUpdate)
                UiType.NUMBER_STEPPER -> Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.background(Color.Gray.copy(0.1f), CircleShape)) { IconButton({ onUpdate(element.copy(value = element.value - 1)) }) { Icon(Icons.Filled.Remove, null) }; Text(element.value.roundToInt().toString(), Modifier.width(30.dp), textAlign = TextAlign.Center); IconButton({ onUpdate(element.copy(value = element.value + 1)) }) { Icon(Icons.Filled.Add, null) } }
                UiType.AVATAR -> Box(Modifier.size(80.dp).clip(CircleShape).background(Color.Gray.copy(0.2f))) { AsyncImage(element.imageUri ?: GlobalState.DEFAULT_AVATAR, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                UiType.SLIDER -> Slider(element.value, { onUpdate(element.copy(value = it)) }, Modifier.width(180.dp), valueRange = 0f..100f)
                UiType.CHECKBOX -> Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(element.checked, { onUpdate(element.copy(checked = it)) }); Text(element.text) }
                else -> Icon(Icons.Filled.Widgets, null, modifier = Modifier.size(50.dp))
            }
        }
        if (isSelected && !element.isLocked) {
            Text("X:${element.offsetX.toInt()} Y:${element.offsetY.toInt()}", modifier = Modifier.align(Alignment.TopStart).background(MaterialTheme.colorScheme.primary).padding(2.dp), color = Color.White, fontSize = 8.sp)
        }
    }
}

@Composable
fun StyledButton(element: UiElement, onUpdate: (UiElement) -> Unit, setEditing: (Boolean) -> Unit) {
    var localEdit by remember { mutableStateOf(false) }
    if (localEdit) { OutlinedTextField(value = element.text, onValueChange = { onUpdate(element.copy(text = it)) }, modifier = Modifier.width(140.dp), trailingIcon = { IconButton(onClick = { localEdit = false; setEditing(false) }) { Icon(Icons.Default.Check, null) } }, singleLine = true) }
    else { Button(onClick = { localEdit = true; setEditing(true) }) { Text(element.text) } }
}

@Composable
fun StyledLabel(element: UiElement, onUpdate: (UiElement) -> Unit, setEditing: (Boolean) -> Unit) {
    var localEdit by remember { mutableStateOf(false) }
    if (localEdit) { BasicTextField(value = element.text, onValueChange = { onUpdate(element.copy(text = it)) }, modifier = Modifier.widthIn(min = 60.dp).background(Color.Gray.copy(0.2f)).padding(4.dp), cursorBrush = SolidColor(if (GlobalState.isDarkTheme) Color.White else Color.Black), decorationBox = { inner -> Row(verticalAlignment = Alignment.CenterVertically) { inner(); IconButton(onClick = { localEdit = false; setEditing(false) }) { Icon(Icons.Default.Check, null, Modifier.size(14.dp)) } } }) }
    else { Text(element.text, modifier = Modifier.clickable { localEdit = true; setEditing(true) }.padding(8.dp), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface) }
}

@Composable
fun StyledTextField(element: UiElement, onUpdate: (UiElement) -> Unit, setEditing: (Boolean) -> Unit) {
    OutlinedTextField(value = element.text, onValueChange = { onUpdate(element.copy(text = it)) }, modifier = Modifier.width(180.dp).onFocusChanged { setEditing(it.isFocused) }, label = { Text("Ввод") })
}

@Composable
fun StyledImage(element: UiElement) {
    Box(modifier = Modifier.size(120.dp).background(Color.Gray.copy(0.1f), RoundedCornerShape(element.cornerRadius.dp)), contentAlignment = Alignment.Center) {
        if (element.imageUri != null) AsyncImage(model = element.imageUri.toUri(), contentDescription = null, modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(element.cornerRadius.dp)), contentScale = ContentScale.Crop)
        else Icon(Icons.Filled.Image, null, modifier = Modifier.size(40.dp))
    }
}

@Composable
fun StyledDatePicker(element: UiElement, onUpdate: (UiElement) -> Unit) {
    val context = LocalContext.current
    Button(onClick = { val c = Calendar.getInstance(); DatePickerDialog(context, { _, y, m, d -> onUpdate(element.copy(text = "$d/${m+1}/$y")) }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show() }) { Icon(Icons.Filled.CalendarMonth, null); Spacer(Modifier.width(8.dp)); Text(element.text) }
}

@Composable
fun StyledTimePicker(element: UiElement, onUpdate: (UiElement) -> Unit) {
    val context = LocalContext.current
    Button(onClick = { val c = Calendar.getInstance(); TimePickerDialog(context, { _, h, m -> onUpdate(element.copy(text = String.format("%02d:%02d", h, m))) }, c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), true).show() }) { Icon(Icons.Filled.Schedule, null); Spacer(Modifier.width(8.dp)); Text(element.text) }
}

@Composable
fun AccountScreen() {
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) GlobalState.userAvatarUri = uri.toString() }

    Column(Modifier.fillMaxSize().padding(24.dp).verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Профиль", fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(24.dp)); Box(modifier = Modifier.size(120.dp).clip(CircleShape).background(Color.Gray.copy(0.2f)).clickable { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) { AsyncImage(model = GlobalState.userAvatarUri ?: GlobalState.DEFAULT_AVATAR, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        Spacer(Modifier.height(32.dp)); OutlinedTextField(value = GlobalState.userName, onValueChange = { GlobalState.userName = it }, label = { Text("Имя") }, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(16.dp)); OutlinedTextField(value = GlobalState.userPhone, onValueChange = { if (it.length <= 11) GlobalState.userPhone = it.filter { c -> c.isDigit() } }, label = { Text("Телефон") }, modifier = Modifier.fillMaxWidth(), visualTransformation = PhoneVisualTransformation())
        Spacer(Modifier.height(16.dp)); OutlinedTextField(value = GlobalState.userEmail, onValueChange = { GlobalState.userEmail = it }, label = { Text("Почта") }, modifier = Modifier.fillMaxWidth())
        
        Spacer(Modifier.height(32.dp))
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
            Column(Modifier.padding(16.dp)) {
                Text("Ваш тариф: ${GlobalState.userPlan.displayName}", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text(GlobalState.userPlan.description, fontSize = 14.sp)
            }
        }
        
        Spacer(Modifier.height(32.dp)); Button(onClick = { GlobalState.saveToPrefs(context); Toast.makeText(context, "Данные сохранены", Toast.LENGTH_SHORT).show() }, modifier = Modifier.fillMaxWidth().height(56.dp)) { Text("Сохранить изменения") }
    }
}

@Composable
fun PaymentScreen() {
    var num by remember { mutableStateOf("") }
    var exp by remember { mutableStateOf("") }
    var cvc by remember { mutableStateOf("") }
    var cardType by remember { mutableStateOf("МИР") }
    var isBack by remember { mutableStateOf(false) }
    var selectedPlan by remember { mutableStateOf(GlobalState.userPlan) }
    val rotation by animateFloatAsState(if (isBack) 180f else 0f, tween(700), label = "")
    val context = LocalContext.current

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp)) {
        Text("Оплата", fontSize = 28.sp, fontWeight = FontWeight.Bold); Spacer(Modifier.height(24.dp))
        Box(Modifier.fillMaxWidth().height(190.dp).graphicsLayer { rotationY = rotation }.background(Brush.horizontalGradient(listOf(Color(0xFF2B2B2B), Color(0xFF1A1A1A))), RoundedCornerShape(16.dp)).border(1.dp, Color.White.copy(0.2f), RoundedCornerShape(16.dp))) {
            if (rotation < 90f) { Column(Modifier.padding(20.dp).fillMaxSize()) { Row { Text("GOIDA BANK", color = Color.White, fontWeight = FontWeight.Bold); Spacer(Modifier.weight(1f)); Text(cardType, color = Color.White, fontWeight = FontWeight.ExtraBold) }; Spacer(Modifier.weight(1f)); val masked = num.padEnd(16, '0'); val formatted = CardVisualTransformation().filter(AnnotatedString(masked)).text.text; Text(formatted, color = Color.White, fontSize = 22.sp, letterSpacing = 2.sp); Text("EXP: ${if(exp.length>=2) exp.take(2) else "MM"}/${if(exp.length>2) exp.drop(2) else "YY"}", color = Color.White) } }
            else { Box(Modifier.fillMaxSize().graphicsLayer { rotationY = 180f }) { Column { Spacer(Modifier.height(30.dp)); Box(Modifier.fillMaxWidth().height(45.dp).background(Color.Black)); Spacer(Modifier.height(20.dp)); Text(cvc.ifEmpty { "000" }, modifier = Modifier.align(Alignment.End).padding(end=20.dp).background(Color.White).padding(4.dp), color = Color.Black, fontWeight = FontWeight.Bold) } } }
        }
        Spacer(Modifier.height(16.dp)); Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) { listOf("МИР", "Visa", "Mastercard").forEach { type -> FilterChip(selected = cardType == type, onClick = { cardType = type }, label = { Text(type) }) } }
        Spacer(Modifier.height(24.dp)); UserPlan.entries.forEach { plan -> Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable { selectedPlan = plan }.border(if (selectedPlan == plan) 2.dp else 0.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp))) { Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) { RadioButton(selected = selectedPlan == plan, onClick = null); Spacer(Modifier.width(12.dp)); Column { Text(plan.displayName, fontWeight = FontWeight.Bold); Text("${plan.price} ₽/мес", color = MaterialTheme.colorScheme.primary) } } } }
        Spacer(Modifier.height(24.dp)); OutlinedTextField(value = num, onValueChange = { if (it.length <= 16) num = it.filter { c -> c.isDigit() } }, label = { Text("Номер карты") }, modifier = Modifier.fillMaxWidth(), visualTransformation = CardVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
        Row { OutlinedTextField(value = exp, onValueChange = { if (it.length <= 4) exp = it.filter { c -> c.isDigit() } }, label = { Text("ММ/ГГ") }, modifier = Modifier.weight(1f), visualTransformation = DateVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)); Spacer(Modifier.width(12.dp)); OutlinedTextField(value = cvc, onValueChange = { if (it.length <= 3) { cvc = it.filter { c -> c.isDigit() }; isBack = it.isNotEmpty() } }, label = { Text("CVC") }, modifier = Modifier.weight(1f), visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)) }
        Spacer(Modifier.height(32.dp)); Button(onClick = { GlobalState.userPlan = selectedPlan; GlobalState.saveToPrefs(context); Toast.makeText(context, "Оплачено!", Toast.LENGTH_SHORT).show() }, modifier = Modifier.fillMaxWidth().height(56.dp)) { Text("Оплатить ${selectedPlan.price} ₽") }
    }
}

@Composable
fun SettingsScreen(navController: NavController) {
    val context = LocalContext.current
    var langExpanded by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).verticalScroll(rememberScrollState()).padding(24.dp)) {
        Text("Настройки", fontSize = 30.sp, fontWeight = FontWeight.Bold); Spacer(Modifier.height(24.dp))
        
        Text("Размер сетки: ${GlobalState.gridSize.toInt()} dp"); Slider(value = GlobalState.gridSize, onValueChange = { GlobalState.gridSize = it }, valueRange = 10f..60f)
        Text("Скорость перетаскивания: ${String.format("%.1f", GlobalState.dragSpeed)}x"); Slider(value = GlobalState.dragSpeed, onValueChange = { GlobalState.dragSpeed = it }, valueRange = 0.2f..2.0f)
        Text("Прозрачность сетки: ${(GlobalState.gridOpacity * 100).toInt()}%"); Slider(value = GlobalState.gridOpacity, onValueChange = { GlobalState.gridOpacity = it }, valueRange = 0.05f..0.5f)
        
        Spacer(Modifier.height(16.dp)); SettingItem("Тёмная тема", GlobalState.isDarkTheme) { GlobalState.isDarkTheme = it; GlobalState.saveToPrefs(context) }
        SettingItem("Привязка к сетке", GlobalState.snapToGrid) { GlobalState.snapToGrid = it }
        SettingItem("Инструменты справа", GlobalState.toolboxOnRight) { GlobalState.toolboxOnRight = it }
        SettingItem("Режим разработчика", GlobalState.developerMode) { GlobalState.developerMode = it }
        
        Spacer(Modifier.height(16.dp))
        Text("Язык приложения", fontWeight = FontWeight.SemiBold)
        Box {
            OutlinedButton(onClick = { langExpanded = true }, Modifier.fillMaxWidth()) {
                Text(GlobalState.language); Icon(Icons.Default.ArrowDropDown, null)
            }
            DropdownMenu(langExpanded, { langExpanded = false }) {
                listOf("Русский", "English", "Deutsch", "Français").forEach { l ->
                    DropdownMenuItem(text = { Text(l) }, onClick = { GlobalState.language = l; langExpanded = false; GlobalState.saveToPrefs(context) })
                }
            }
        }

        Spacer(Modifier.height(24.dp))
        Button(onClick = { GlobalState.resetProgress(context); Toast.makeText(context, "Данные сброшены", Toast.LENGTH_SHORT).show(); navController.navigate(AppRoutes.SPLASH) { popUpTo(0) } }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) { Text("Сбросить весь прогресс", color = Color.White) }
        
        Spacer(Modifier.height(32.dp)); Button(onClick = { GlobalState.saveToPrefs(context); navController.popBackStack() }, modifier = Modifier.fillMaxWidth().height(56.dp)) { Text("Вернуться") }
    }
}

@Composable fun SettingItem(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) { Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) { Text(label, Modifier.weight(1f)); Switch(checked, onCheckedChange) } }
@Composable fun DotGridBackground(offset: Offset, scale: Float) { val color = MaterialTheme.colorScheme.onSurface.copy(GlobalState.gridOpacity); Canvas(Modifier.fillMaxSize()) { val step = GlobalState.gridSize.dp.toPx() * scale; if (step <= 0) return@Canvas; val startX = ((offset.x % step) + step) % step; val startY = ((offset.y % step) + step) % step; var x = startX - step; while (x < size.width + step) { var y = startY - step; while (y < size.height + step) { drawCircle(color, 1.dp.toPx(), Offset(x, y)); y += step }; x += step } } }
@Composable fun BottomActionBar(navController: NavController) { val route = navController.currentBackStackEntryAsState().value?.destination?.route; NavigationBar { NavigationBarItem(route == AppRoutes.MAIN, { navController.navigate(AppRoutes.MAIN) }, { Icon(Icons.Filled.DesignServices, null) }, label = { Text("Холст") }); NavigationBarItem(route == AppRoutes.ACCOUNT, { navController.navigate(AppRoutes.ACCOUNT) }, { Icon(Icons.Filled.AccountBox, null) }, label = { Text("Аккаунт") }); NavigationBarItem(route == AppRoutes.PAYMENT, { navController.navigate(AppRoutes.PAYMENT) }, { Icon(Icons.Filled.Payments, null) }, label = { Text("Оплата") }); NavigationBarItem(route == AppRoutes.SETTINGS, { navController.navigate(AppRoutes.SETTINGS) }, { Icon(Icons.Filled.Settings, null) }, label = { Text("Опции") }); NavigationBarItem(route == AppRoutes.HELP, { navController.navigate(AppRoutes.HELP) }, { Icon(Icons.AutoMirrored.Filled.Help, null) }, label = { Text("Помощь") }) } }
@Composable fun ToolboxPanel(modifier: Modifier, onAdd: (UiType) -> Unit, names: Map<UiType, String>) { val icons = mapOf(UiType.BUTTON to Icons.Filled.SmartButton, UiType.LABEL to Icons.Filled.TextFields, UiType.TEXT_INPUT to Icons.Filled.Input, UiType.IMAGE to Icons.Filled.Image, UiType.SWITCH to Icons.Filled.ToggleOn, UiType.SLIDER to Icons.Filled.LinearScale, UiType.DATE_PICKER to Icons.Filled.CalendarMonth, UiType.NUMBER_STEPPER to Icons.Filled.PlusOne, UiType.CHECKBOX to Icons.Filled.CheckBox, UiType.PROGRESS_BAR to Icons.Filled.HourglassEmpty, UiType.DROPDOWN to Icons.Filled.ArrowDropDownCircle); LazyColumn(modifier.background(MaterialTheme.colorScheme.surface)) { items(icons.keys.toList()) { type -> Column(Modifier.fillMaxWidth().clickable { onAdd(type) }.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) { Icon(icons[type]!!, null, tint = MaterialTheme.colorScheme.primary); Text(names[type] ?: "", fontSize = 10.sp) } } } }
@Composable fun HelpScreen() { Column(Modifier.fillMaxSize().padding(24.dp).verticalScroll(rememberScrollState())) { Text("Помощь", fontSize = 32.sp, fontWeight = FontWeight.Bold); Spacer(Modifier.height(24.dp)); Text("• Перетаскивание: зажмите элемент одним пальцем и плавно двигайте. Мы оптимизировали чувствительность.\n• Масштаб элемента: используйте два пальца (щипок) на выбранном элементе.\n• Инспектор: появляется снизу при выборе элемента для настройки прозрачности и скругления.\n• Дублирование: иконка 'Копировать' в инспекторе создает клон элемента.", color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f)) } }
