package com.serviseyem.ui.screens.dashboard.components

import androidx.compose.foundation.layout.*
import com.serviseyem.ui.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import com.serviseyem.ui.components.MapPointPickerDialog
import com.serviseyem.utils.LandmarkAddress
import com.serviseyem.utils.VisualThemePalette
import java.util.Locale

@Composable
fun UnifiedSettingsSection(
    name: String,
    phone: String,
    cityArea: String,
    description: String,
    workingHours: String = "",
    isAvailable: Boolean = true,
    latitude: Double = 0.0,
    longitude: Double = 0.0,
    themeColors: VisualThemePalette,
    onUpdateLocation: ((lat: Double, lng: Double) -> Unit)? = null,
    onSaveProfile: (name: String, phone: String, cityArea: String, description: String, workingHours: String, isAvailable: Boolean) -> Unit,
    onChangePassword: (oldPass: String, newPass: String) -> Unit
) {
    val context = LocalContext.current
    var nameInput by remember(name) { mutableStateOf(name) }
    var phoneInput by remember(phone) { mutableStateOf(phone) }
    var cityAreaInput by remember(cityArea) { mutableStateOf(cityArea) }
    var descInput by remember(description) { mutableStateOf(description) }
    var hoursInput by remember(workingHours) { mutableStateOf(workingHours) }
    var availableState by remember(isAvailable) { mutableStateOf(isAvailable) }
    var currentLat by remember(latitude) { mutableDoubleStateOf(latitude) }
    var currentLng by remember(longitude) { mutableDoubleStateOf(longitude) }
    var showMapPicker by remember { mutableStateOf(false) }

    var oldPasswordInput by remember { mutableStateOf("") }
    var newPasswordInput by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // Business / Profile Details Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
            shape = RoundedCornerShape(16.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.08f))
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(text = "📝 تعديل البيانات العامة والمهنية", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)

                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("الاسم / اسم المنشأة") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = themeColors.accent)
                )

                OutlinedTextField(
                    value = phoneInput,
                    onValueChange = { /* Read only */ },
                    label = { Text("رقم الهاتف المسجل (غير قابل للتعديل 🔒)") },
                    enabled = false,
                    readOnly = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        disabledBorderColor = Color.Gray.copy(alpha = 0.5f),
                        disabledTextColor = Color.LightGray,
                        disabledLabelColor = Color.Gray
                    )
                )

                OutlinedTextField(
                    value = cityAreaInput,
                    onValueChange = { cityAreaInput = it },
                    label = { Text("المدينة والحي") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = themeColors.accent)
                )

                OutlinedTextField(
                    value = descInput,
                    onValueChange = { descInput = it },
                    label = { Text("الوصف التعريفي / التخصص") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = themeColors.accent)
                )

                OutlinedTextField(
                    value = hoursInput,
                    onValueChange = { hoursInput = it },
                    label = { Text("ساعات وأوقات العمل (مثال: 8 ص - 10 م)") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = themeColors.accent)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (availableState) "حالة التوفر: متاح لاستقبال الطلبات 🟢" else "حالة التوفر: مشغول / غير متاح 🔴",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (availableState) Color(0xFF10B981) else Color(0xFFEF4444),
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = availableState,
                        onCheckedChange = { availableState = it },
                        modifier = Modifier.testTag("availability_switch"),
                        colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF10B981))
                    )
                }

                if (onUpdateLocation != null) {
                    val hasValidCoords = LandmarkAddress.isValid(currentLat, currentLng)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF0F172A).copy(alpha = 0.55f),
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            if (hasValidCoords) Color(0xFF10B981).copy(alpha = 0.45f) else Color(0xFFF59E0B).copy(alpha = 0.45f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LocationOn,
                                    contentDescription = null,
                                    tint = if (hasValidCoords) Color(0xFF10B981) else Color(0xFFF59E0B)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (hasValidCoords) "الموقع الجغرافي مسجل على الخريطة" else "لم يتم ضبط موقع GPS دقيق بعد",
                                        color = Color.White,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (hasValidCoords) {
                                            "الإحداثيات: ${String.format(Locale.US, "%.5f", currentLat)}, ${String.format(Locale.US, "%.5f", currentLng)}"
                                        } else {
                                            "حدّد موقع نشاطك بدقة ليتمكن العملاء من الملاحة إليك"
                                        },
                                        color = Color(0xFF94A3B8),
                                        fontSize = 11.sp
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = { showMapPicker = true },
                                shape = RoundedCornerShape(10.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, themeColors.accent),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("dashboard_pick_location_button")
                            ) {
                                Text(
                                    text = "تحديد / تعديل الموقع على الخريطة 📍",
                                    color = themeColors.accent,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                Button(
                    onClick = {
                        val trimmedName = nameInput.trim()
                        if (trimmedName.isBlank()) {
                            android.widget.Toast.makeText(context, "يرجى إدخال الاسم أو اسم المنشأة", android.widget.Toast.LENGTH_SHORT).show()
                        } else {
                            onSaveProfile(
                                trimmedName,
                                phoneInput.trim(),
                                cityAreaInput.trim(),
                                descInput.trim(),
                                hoursInput.trim(),
                                availableState
                            )
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("save_profile_button")
                ) {
                    Text("حفظ التغيرات 💾", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.Black)
                }
            }
        }

        // Change Password Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
            shape = RoundedCornerShape(16.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.08f))
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(text = "🔒 تغيير كلمة المرور", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)

                OutlinedTextField(
                    value = oldPasswordInput,
                    onValueChange = { oldPasswordInput = it },
                    label = { Text("كلمة المرور الحالية") },
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = newPasswordInput,
                    onValueChange = { newPasswordInput = it },
                    label = { Text("كلمة المرور الجديدة (7 خانات على الأقل)") },
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = {
                        val cleanOld = oldPasswordInput.trim()
                        val cleanNew = newPasswordInput.trim()
                        if (cleanNew.length < 7) {
                            android.widget.Toast.makeText(context, "كلمة المرور الجديدة يجب أن تكون 7 خانات على الأقل", android.widget.Toast.LENGTH_SHORT).show()
                        } else {
                            onChangePassword(cleanOld, cleanNew)
                            oldPasswordInput = ""
                            newPasswordInput = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3B82F6)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("change_password_button"),
                    enabled = oldPasswordInput.isNotBlank() && newPasswordInput.isNotBlank()
                ) {
                    Text("تحديث كلمة المرور 🔑", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }
            }
        }
    }

    if (showMapPicker && onUpdateLocation != null) {
        MapPointPickerDialog(
            initialLat = currentLat,
            initialLng = currentLng,
            initialCity = cityAreaInput.ifBlank { "صنعاء" },
            themeColors = themeColors,
            onDismiss = { showMapPicker = false },
            onConfirm = { newLat, newLng ->
                currentLat = newLat
                currentLng = newLng
                showMapPicker = false
                onUpdateLocation(newLat, newLng)
                android.widget.Toast.makeText(context, "تم تحديث الموقع الجغرافي وحفظه بنجاح ✓", android.widget.Toast.LENGTH_SHORT).show()
            }
        )
    }
}
