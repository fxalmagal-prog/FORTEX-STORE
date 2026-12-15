package com.fortex.store

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

private val Navy = Color(0xFF080D18)
private val Panel = Color(0xFF121C2D)
private val Blue = Color(0xFF3B82F6)
private val Muted = Color(0xFF9AAAC2)

data class StoreApp(
    val id: String,
    val name: String,
    val description: String,
    val version: String,
    val category: String,
    val iconUrl: String,
    val apkUrl: String,
    val published: Boolean
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { FortexStoreApp() }
    }
}

@Composable
private fun FortexStoreApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var apps by remember { mutableStateOf<List<StoreApp>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("أهلًا بك في متجر FORTEX") }
    var search by remember { mutableStateOf("") }
    var adminToken by remember { mutableStateOf<String?>(null) }
    var adminDialog by remember { mutableStateOf(false) }
    var editorDialog by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<StoreApp?>(null) }

    suspend fun refresh() {
        loading = true
        try {
            apps = SupabaseApi.listApps(adminToken)
            message = "تم تحديث التطبيقات"
        } catch (e: Exception) {
            message = e.message ?: "تعذر تحميل التطبيقات"
        } finally {
            loading = false
        }
    }

    LaunchedEffect(Unit) { refresh() }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Blue,
            background = Navy,
            surface = Panel,
            onBackground = Color.White,
            onSurface = Color.White
        )
    ) {
        Scaffold(
            containerColor = Navy,
            topBar = {
                Column(
                    Modifier.fillMaxWidth().background(Panel).padding(18.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("FORTEX STORE", style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Black, color = Color.White)
                            Text("YOUR APPS. YOUR WORLD.", color = Muted,
                                style = MaterialTheme.typography.labelSmall)
                        }
                        IconButton(onClick = { scope.launch { refresh() } }) {
                            Icon(Icons.Default.Refresh, contentDescription = "تحديث", tint = Color.White)
                        }
                        IconButton(onClick = { adminDialog = true }) {
                            Icon(Icons.Default.AdminPanelSettings, contentDescription = "الإدارة",
                                tint = Blue)
                        }
                    }
                }
            },
            floatingActionButton = {
                if (adminToken != null) {
                    FloatingActionButton(
                        onClick = { editing = null; editorDialog = true },
                        containerColor = Blue,
                        contentColor = Color.White
                    ) { Icon(Icons.Default.Add, contentDescription = "إضافة تطبيق") }
                }
            }
        ) { padding ->
            Column(Modifier.padding(padding).fillMaxSize().padding(horizontal = 16.dp)) {
                Spacer(Modifier.height(16.dp))
                OutlinedTextField(
                    value = search, onValueChange = { search = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("ابحث عن تطبيق...") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )
                Spacer(Modifier.height(12.dp))
                Text(message, color = Muted, style = MaterialTheme.typography.bodySmall)
                if (loading) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                }
                val visible = apps.filter {
                    (it.name + it.description + it.category).contains(search, ignoreCase = true)
                }
                if (visible.isEmpty() && !loading) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("لا توجد تطبيقات للعرض حاليًا", color = Muted)
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(top = 12.dp, bottom = 90.dp)
                    ) {
                        items(visible, key = { it.id }) { item ->
                            AppCard(
                                item = item,
                                isAdmin = adminToken != null,
                                onDownload = {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(item.apkUrl)))
                                    }.onFailure { message = "رابط التحميل غير صالح" }
                                },
                                onEdit = { editing = item; editorDialog = true },
                                onDelete = {
                                    scope.launch {
                                        try {
                                            SupabaseApi.deleteApp(adminToken!!, item.id)
                                            refresh()
                                        } catch (e: Exception) { message = e.message ?: "فشل الحذف" }
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }

        if (adminDialog) {
            AdminLoginDialog(
                onDismiss = { adminDialog = false },
                onLogin = { email, password ->
                    scope.launch {
                        try {
                            adminToken = SupabaseApi.login(email, password)
                            adminDialog = false
                            refresh()
                            message = "تم تسجيل الدخول. إذا لم تظهر أدوات الإدارة، تحقق من صلاحية admin."
                        } catch (e: Exception) { message = e.message ?: "فشل تسجيل الدخول" }
                    }
                },
                onLogout = {
                    adminToken = null
                    adminDialog = false
                    scope.launch { refresh() }
                },
                loggedIn = adminToken != null
            )
        }

        if (editorDialog) {
            AppEditorDialog(
                initial = editing,
                onDismiss = { editorDialog = false },
                onSave = { name, desc, version, category, icon, apk, published ->
                    scope.launch {
                        try {
                            if (editing == null) {
                                SupabaseApi.createApp(adminToken!!, name, desc, version, category, icon, apk, published)
                            } else {
                                SupabaseApi.updateApp(adminToken!!, editing!!.id, name, desc, version, category, icon, apk, published)
                            }
                            editorDialog = false
                            refresh()
                        } catch (e: Exception) { message = e.message ?: "تعذر حفظ التطبيق" }
                    }
                }
            )
        }
    }
}

@Composable
private fun AppCard(
    item: StoreApp,
    isAdmin: Boolean,
    onDownload: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Panel),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(48.dp).background(Color(0xFF1D3152), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) { Text("F", color = Blue, fontWeight = FontWeight.Black,
                    style = MaterialTheme.typography.headlineMedium) }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(item.name, fontWeight = FontWeight.Bold)
                    Text("${item.category} • الإصدار ${item.version}", color = Muted,
                        style = MaterialTheme.typography.labelSmall)
                }
                if (!item.published) AssistChip(onClick = {}, label = { Text("مخفي") })
            }
            Spacer(Modifier.height(10.dp))
            Text(item.description, color = Muted, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onDownload, enabled = item.apkUrl.startsWith("https://")) {
                    Text("تحميل APK")
                }
                if (isAdmin) {
                    OutlinedButton(onClick = onEdit) { Text("تعديل") }
                    OutlinedButton(onClick = onDelete) { Text("حذف") }
                }
            }
        }
    }
}

@Composable
private fun AdminLoginDialog(
    onDismiss: () -> Unit,
    onLogin: (String, String) -> Unit,
    onLogout: () -> Unit,
    loggedIn: Boolean
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (loggedIn) "إدارة المتجر" else "دخول المدير") },
        text = {
            if (loggedIn) Text("أنت مسجل دخول كمدير.")
            else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(email, { email = it }, label = { Text("البريد الإلكتروني") },
                    singleLine = true)
                OutlinedTextField(password, { password = it }, label = { Text("كلمة المرور") },
                    singleLine = true)
            }
        },
        confirmButton = {
            TextButton(onClick = { if (loggedIn) onLogout() else onLogin(email.trim(), password) }) {
                Text(if (loggedIn) "تسجيل الخروج" else "دخول")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إغلاق") } }
    )
}

@Composable
private fun AppEditorDialog(
    initial: StoreApp?,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, String, Boolean) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var desc by remember { mutableStateOf(initial?.description ?: "") }
    var version by remember { mutableStateOf(initial?.version ?: "1.0.0") }
    var category by remember { mutableStateOf(initial?.category ?: "Tools") }
    var icon by remember { mutableStateOf(initial?.iconUrl ?: "") }
    var apk by remember { mutableStateOf(initial?.apkUrl ?: "") }
    var published by remember { mutableStateOf(initial?.published ?: true) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "إضافة تطبيق" else "تعديل التطبيق") },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 480.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedTextField(name, { name = it }, label = { Text("اسم التطبيق") }, singleLine = true)
                OutlinedTextField(desc, { desc = it }, label = { Text("الوصف") })
                OutlinedTextField(version, { version = it }, label = { Text("الإصدار") }, singleLine = true)
                OutlinedTextField(category, { category = it }, label = { Text("التصنيف") }, singleLine = true)
                OutlinedTextField(icon, { icon = it }, label = { Text("رابط الأيقونة HTTPS") }, singleLine = true)
                OutlinedTextField(apk, { apk = it }, label = { Text("رابط APK HTTPS") }, singleLine = true)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = published, onCheckedChange = { published = it })
                    Text("نشر التطبيق للعامة")
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank() && version.isNotBlank() && apk.startsWith("https://"),
                onClick = { onSave(name.trim(), desc.trim(), version.trim(), category.trim(),
                    icon.trim(), apk.trim(), published) }
            ) { Text("حفظ") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

private object SupabaseApi {
    private val client = OkHttpClient()
    private val jsonType = "application/json; charset=utf-8".toMediaType()

    private fun config() {
        if (BuildConfig.SUPABASE_URL.isBlank() || BuildConfig.SUPABASE_ANON_KEY.isBlank()) {
            throw IOException("أضف SUPABASE_URL و SUPABASE_ANON_KEY في secrets.properties ثم أعد البناء.")
        }
    }

    private fun request(path: String, token: String? = null, method: String = "GET",
                        body: JSONObject? = null, prefer: String? = null): String {
        config()
        val base = BuildConfig.SUPABASE_URL.trimEnd('/')
        val builder = Request.Builder()
            .url("$base$path")
            .header("apikey", BuildConfig.SUPABASE_ANON_KEY)
            .header("Authorization", "Bearer ${token ?: BuildConfig.SUPABASE_ANON_KEY}")
        if (prefer != null) builder.header("Prefer", prefer)
        val requestBody = body?.toString()?.toRequestBody(jsonType)
        when (method) {
            "POST" -> builder.post(requestBody ?: "{}".toRequestBody(jsonType))
            "PATCH" -> builder.patch(requestBody ?: "{}".toRequestBody(jsonType))
            "DELETE" -> builder.delete()
            else -> builder.get()
        }
        client.newCall(builder.build()).execute().use { response ->
            val result = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val detail = runCatching { JSONObject(result).optString("message") }.getOrNull()
                throw IOException(detail?.takeIf { it.isNotBlank() } ?: "HTTP ${response.code}: تعذر تنفيذ الطلب")
            }
            return result
        }
    }

    suspend fun login(email: String, password: String): String = withContext(Dispatchers.IO) {
        require(email.isNotBlank() && password.isNotBlank()) { "أدخل البريد وكلمة المرور" }
        val body = JSONObject().put("email", email).put("password", password)
        val result = request("/auth/v1/token?grant_type=password", method = "POST", body = body)
        val token = JSONObject(result).optString("access_token")
        if (token.isBlank()) throw IOException("لم يرجع خادم المصادقة رمز دخول")
        token
    }

    suspend fun listApps(token: String?): List<StoreApp> = withContext(Dispatchers.IO) {
        val query = if (token == null)
            "/rest/v1/apps?select=*&is_published=eq.true&order=created_at.desc"
        else "/rest/v1/apps?select=*&order=created_at.desc"
        val array = JSONArray(request(query, token))
        (0 until array.length()).map { i ->
            val o = array.getJSONObject(i)
            StoreApp(
                id = o.optString("id"),
                name = o.optString("name"),
                description = o.optString("description"),
                version = o.optString("version"),
                category = o.optString("category"),
                iconUrl = o.optString("icon_url"),
                apkUrl = o.optString("apk_url"),
                published = o.optBoolean("is_published", false)
            )
        }
    }

    private fun payload(name: String, desc: String, version: String, category: String,
                        icon: String, apk: String, published: Boolean) = JSONObject()
        .put("name", name).put("description", desc).put("version", version)
        .put("category", category).put("icon_url", icon).put("apk_url", apk)
        .put("is_published", published)

    suspend fun createApp(token: String, name: String, desc: String, version: String,
                          category: String, icon: String, apk: String, published: Boolean) =
        withContext(Dispatchers.IO) {
            request("/rest/v1/apps", token, "POST",
                payload(name, desc, version, category, icon, apk, published), "return=representation")
        }

    suspend fun updateApp(token: String, id: String, name: String, desc: String, version: String,
                          category: String, icon: String, apk: String, published: Boolean) =
        withContext(Dispatchers.IO) {
            request("/rest/v1/apps?id=eq.$id", token, "PATCH",
                payload(name, desc, version, category, icon, apk, published), "return=representation")
        }

    suspend fun deleteApp(token: String, id: String) = withContext(Dispatchers.IO) {
        request("/rest/v1/apps?id=eq.$id", token, "DELETE")
    }
}
