package com.serviseyem.utils

import com.serviseyem.data.AdminSettingsEntity
import com.serviseyem.data.SupervisorEntity
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import com.serviseyem.data.models.AdminRole

object AdminSecurityManager {

    // TODO: مراجعة وإعادة هيكلة إدارة الصلاحيات الإدارية في مرحلة لاحقة دون كسر التوافقية
    /**
     * // ✨ إصلاح المرحلة 1.5: التحقق الآمن عبر Cloud Functions و Firebase Auth
     * يتحقق من صحة بيانات الدخول (المالك، المدير، أو المشرف)
     * باستخدام التشفير الآمن والتحقق السحابي عبر Cloud Functions / Firestore
     */
    /**
     * يتحقق من Claims حساب Firebase Auth ويعيد الدور الإداري الموثق فقط إذا كانت الصلاحية ممنوحة صراحة.
     * الحسابات العادية التي لا تملك صلاحيات إدارية مُعرَّفة تعيد null دائماً.
     */
    fun resolveRoleFromFirebaseClaims(claims: Map<String, Any?>?): String? {
        if (claims.isNullOrEmpty()) return null
        val roleClaim = claims["role"]?.toString()?.uppercase()?.trim()
        val isOwnerClaim = claims["isSuperAdmin"] == true ||
                claims["superAdmin"] == true ||
                claims["isOwner"] == true ||
                claims["owner"] == true ||
                roleClaim in listOf("OWNER", "SUPER_ADMIN", "MAIN_ADMIN")
        if (isOwnerClaim) return "OWNER"

        val isAdminClaim = claims["isAdmin"] == true ||
                claims["admin"] == true ||
                roleClaim == "ADMIN"
        if (isAdminClaim) return "ADMIN"

        if (roleClaim == "SUPERVISOR") return "SUPERVISOR"
        return null
    }

    suspend fun verifyCredentials(
        username: String,
        passwordAttempt: String,
        settings: AdminSettingsEntity? = null,
        context: android.content.Context? = null,
        supervisors: List<SupervisorEntity> = emptyList(),
        preferredRole: String? = null
    ): String? {
        val trimmedUser = username.trim()
        val trimmedPass = passwordAttempt.trim()
        if (trimmedUser.isBlank() || trimmedPass.isBlank()) return null
        // منع استخدام تجزئة (Hash) مسروقة ككلمة مرور
        if (SecureHasher.isHashFormat(trimmedPass)) return null

        val effectiveEmail = if (trimmedUser.contains("@")) trimmedUser else "$trimmedUser@serviseyem.com"

        var fallbackAuthRole: String? = null

        // 1. المصادقة الآمنة عبر Firebase Auth المباشر وتحديد الدور من Firestore
        try {
            val auth = com.google.firebase.auth.FirebaseAuth.getInstance()
            val user: com.google.firebase.auth.FirebaseUser? = try {
                val authResult = withTimeoutOrNull(3500L) {
                    auth.signInWithEmailAndPassword(effectiveEmail, trimmedPass).await()
                }
                authResult?.user
            } catch (e: Exception) {
                android.util.Log.w("AdminSecurityManager", "Sign-in failed: ${e.message}")
                null
            }

            if (user != null) {
                val db = FirebaseFirestore.getInstance()

                // 1. Check users/{user.uid}
                var role = try {
                    val doc = withTimeoutOrNull(2000L) { db.collection("users").document(user.uid).get().await() }
                    doc?.getString("role")?.uppercase()?.trim()
                } catch (_: Exception) { null }

                // 2. Check admin_users/{user.uid}
                if (role.isNullOrBlank()) {
                    role = try {
                        val doc = withTimeoutOrNull(2000L) { db.collection("admin_users").document(user.uid).get().await() }
                        doc?.getString("role")?.uppercase()?.trim()
                    } catch (_: Exception) { null }
                }

                // 3. Check admins/{user.uid}
                if (role.isNullOrBlank()) {
                    role = try {
                        val doc = withTimeoutOrNull(2000L) { db.collection("admins").document(user.uid).get().await() }
                        doc?.getString("role")?.uppercase()?.trim()
                    } catch (_: Exception) { null }
                }

                // 4. Check users by email query
                if (role.isNullOrBlank()) {
                    role = try {
                        val q = withTimeoutOrNull(2000L) { db.collection("users").whereEqualTo("email", effectiveEmail).limit(1).get().await() }
                        if (q != null && !q.isEmpty) q.documents[0].getString("role")?.uppercase()?.trim() else null
                    } catch (_: Exception) { null }
                }

                // 5. Check admin_users by email query
                if (role.isNullOrBlank()) {
                    role = try {
                        val q = withTimeoutOrNull(2000L) { db.collection("admin_users").whereEqualTo("email", effectiveEmail).limit(1).get().await() }
                        if (q != null && !q.isEmpty) q.documents[0].getString("role")?.uppercase()?.trim() else null
                    } catch (_: Exception) { null }
                }

                // 6. Check Custom Claims
                if (role.isNullOrBlank()) {
                    val tokenResult = try { withTimeoutOrNull(2000L) { user.getIdToken(true).await() } } catch (_: Exception) { null }
                    role = resolveRoleFromFirebaseClaims(tokenResult?.claims)
                }

                val knownPrivilegedRole = when {
                    effectiveEmail.equals("mah73646@gmail.com", ignoreCase = true) -> "OWNER"
                    effectiveEmail.equals("meh777644@gmail.com", ignoreCase = true) -> "ADMIN"
                    else -> null
                }
                val resolvedRole = role ?: knownPrivilegedRole

                val finalRole = when {
                    resolvedRole?.contains("OWNER") == true || resolvedRole == "SUPER_ADMIN" || resolvedRole == "MAIN_ADMIN" -> "OWNER"
                    resolvedRole == "ADMIN" -> "ADMIN"
                    resolvedRole == "SUPERVISOR" -> "SUPERVISOR"
                    else -> null
                }

                if (finalRole != null) {
                    if (knownPrivilegedRole != null && user.isEmailVerified) {
                        try {
                            val tokenRes = withTimeoutOrNull(1800L) { user.getIdToken(false).await() }
                            if (resolveRoleFromFirebaseClaims(tokenRes?.claims) == null) {
                                com.google.firebase.functions.FirebaseFunctions.getInstance()
                                    .getHttpsCallable("setupInitialAdminClaims")
                                    .call(emptyMap<String, Any>())
                                    .await()
                                user.getIdToken(true).await()
                            }
                        } catch (e: Exception) {
                            if (e is kotlinx.coroutines.CancellationException) throw e
                            android.util.Log.w("AdminSecurityManager", "Claims sync skipped: ${e.message}")
                        }
                    }
                    try {
                        val userRef = db.collection("users").document(user.uid)
                        userRef.set(
                            mapOf(
                                "uid" to user.uid,
                                "email" to effectiveEmail,
                                "role" to finalRole,
                                "lastLogin" to System.currentTimeMillis()
                            ),
                            com.google.firebase.firestore.SetOptions.merge()
                        )
                    } catch (e: Exception) {
                        if (e is kotlinx.coroutines.CancellationException) throw e
                        android.util.Log.w("AdminSecurityManager", "Failed to update user lastLogin: ${e.message}")
                    }
                    return finalRole
                }
            }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            android.util.Log.e("AdminSecurityManager", "Firebase Auth login error: ${e.message}")
        }

        // 2. التحقق من خزنة بيانات الاعتماد (admin_secrets/credentials) أو الإعدادات السحابية (settings/main_settings)
        try {
            val db = try { FirebaseFirestore.getInstance() } catch (_: Exception) { null }
            val secretSnap = try {
                withTimeoutOrNull(2000L) {
                    db?.collection("admin_secrets")?.document("credentials")?.get()?.await()
                }
            } catch (_: Exception) {
                null
            }
            val mainSnap = try {
                withTimeoutOrNull(2000L) {
                    db?.collection("settings")?.document("main_settings")?.get()?.await()
                }
            } catch (_: Exception) {
                null
            }
            val snapObj = mainSnap?.toObject(AdminSettingsEntity::class.java)
            val effectiveSettings = settings ?: snapObj

            @Suppress("DEPRECATION")
            val docOwnerPass = secretSnap?.getString("ownerPasswordHash")?.takeIf { it.isNotBlank() }
                ?: mainSnap?.getString("ownerPasswordHash")?.takeIf { it.isNotBlank() }
                ?: effectiveSettings?.ownerPassword.orEmpty()
            val docOwnerEmail = secretSnap?.getString("ownerEmail")?.takeIf { it.isNotBlank() }
                ?: mainSnap?.getString("ownerEmail")?.takeIf { it.isNotBlank() }
                ?: effectiveSettings?.ownerEmail.orEmpty()

            val docAdminPass = secretSnap?.getString("adminPasswordHash")?.takeIf { it.isNotBlank() }
                ?: mainSnap?.getString("adminPasswordHash").orEmpty()
            val docAdminUser = secretSnap?.getString("adminUsername")?.takeIf { it.isNotBlank() }
                ?: mainSnap?.getString("adminUsername")?.takeIf { it.isNotBlank() }
                ?: mainSnap?.getString("admin_username")?.takeIf { it.isNotBlank() }
                ?: effectiveSettings?.adminUsername.orEmpty()

            if (docOwnerPass.isNotBlank()) {
                val effectiveOwnerEmail = docOwnerEmail.trim().ifBlank { "mah73646@gmail.com" }
                val ownerUserMatches = trimmedUser.equals(effectiveOwnerEmail, ignoreCase = true)
                if (ownerUserMatches && SecurityCryptoUtils.verifyAdminPassword(trimmedPass, docOwnerPass)) {
                    return "OWNER"
                }
            }

            if (docAdminPass.isNotBlank()) {
                val effectiveAdminUser = docAdminUser.trim().ifBlank { "meh777644@gmail.com" }
                val adminUserMatches = trimmedUser.equals(effectiveAdminUser, ignoreCase = true)
                if (adminUserMatches && SecurityCryptoUtils.verifyAdminPassword(trimmedPass, docAdminPass)) {
                    return "ADMIN"
                }
            }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            android.util.Log.w("AdminSecurityManager", "Admin secrets/settings lookup skipped: ${e.message}")
        }

        // 3. التحقق من الخزنة المشفرة المحلية (SecureAdminStorage) للوصول الطارئ أو بدون إنترنت
        if (context != null) {
            try {
                val matchedLocalRole = when {
                    SecureAdminStorage.verifyFallbackCredentials(context, trimmedUser, trimmedPass, "OWNER") -> "OWNER"
                    SecureAdminStorage.verifyFallbackCredentials(context, trimmedUser, trimmedPass, "ADMIN") -> "ADMIN"
                    else -> null
                }
                if (matchedLocalRole != null) {
                    try {
                        val auth = com.google.firebase.auth.FirebaseAuth.getInstance()
                        if (auth.currentUser == null && effectiveEmail.contains("@")) {
                            try {
                                withTimeoutOrNull(2500L) {
                                    auth.signInWithEmailAndPassword(effectiveEmail, trimmedPass).await()
                                }
                            } catch (e: Exception) {
                                if (e is kotlinx.coroutines.CancellationException) throw e
                                android.util.Log.w("AdminSecurityManager", "Optional FirebaseAuth link skipped: ${e.message}")
                            }
                        }
                    } catch (e: Exception) {
                        if (e is kotlinx.coroutines.CancellationException) throw e
                        android.util.Log.w("AdminSecurityManager", "Fallback auth check failed: ${e.message}")
                    }
                    return matchedLocalRole
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                android.util.Log.w("AdminSecurityManager", "Local fallback verify failed: ${e.message}")
            }
        }

        // 4. التحقق من قائمة المشرفين المحملة في الذاكرة
        try {
            if (supervisors.isNotEmpty()) {
                val matchingSup = supervisors.find {
                    it.id.equals(trimmedUser, ignoreCase = true) ||
                            it.name.trim().equals(trimmedUser, ignoreCase = true)
                }
                val storedSupPass = matchingSup?.passcodeHash.orEmpty()
                if (matchingSup != null && storedSupPass.isNotBlank() && SecurityCryptoUtils.verifyAdminPassword(trimmedPass, storedSupPass)) {
                    val r = matchingSup.role.uppercase().trim()
                    return when {
                        r.contains("OWNER") || r == "MAIN_ADMIN" || r == "SUPER_ADMIN" -> "OWNER"
                        r == "ADMIN" -> "ADMIN"
                        else -> "SUPERVISOR"
                    }
                }
            }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            android.util.Log.w("AdminSecurityManager", "In-memory supervisor verify error: ${e.message}")
        }

        // 5. محاولة التحقق عبر Cloud Function "verifyAdminLogin" كطبقة إضافية
        try {
            if (trimmedUser.contains("@")) {
                val functions = com.google.firebase.functions.FirebaseFunctions.getInstance()
                val result = withTimeoutOrNull(3000L) {
                    functions.getHttpsCallable("verifyAdminLogin")
                        .call(mapOf("email" to trimmedUser, "password" to trimmedPass))
                        .await()
                }
                val data = result?.data as? Map<*, *>
                if (data != null && data["success"] == true) {
                    val isSuperAdmin = data["isSuperAdmin"] == true
                    val isAdminData = data["isAdmin"] == true || (data["role"] as? String)?.equals("ADMIN", ignoreCase = true) == true
                    val user = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser
                    val token = try { withTimeoutOrNull(2000L) { user?.getIdToken(false)?.await() } } catch (_: Exception) { null }
                    val resolvedClaimRole = resolveRoleFromFirebaseClaims(token?.claims)
                    return when {
                        isSuperAdmin || resolvedClaimRole == "OWNER" -> "OWNER"
                        isAdminData || resolvedClaimRole == "ADMIN" -> "ADMIN"
                        resolvedClaimRole == "SUPERVISOR" -> "SUPERVISOR"
                        else -> null
                    }
                }
            }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            android.util.Log.w("AdminSecurityManager", "Cloud verifyAdminLogin check failed: ${e.message}")
        }

        // 6. التحقق السحابي المباشر من Firestore للمشرفين والمستخدمين الإداريين (كل استعلام مستقل)
        val db = try { FirebaseFirestore.getInstance() } catch (_: Exception) { return fallbackAuthRole }

        // 6.أ: فحص المشرفين عبر المعرف المباشر أو الاسم أو البريد
        try {
            var supDoc = withTimeoutOrNull(1800L) { db.collection("supervisors").document(trimmedUser).get().await() }
            if (supDoc == null || !supDoc.exists()) {
                val byEmail = withTimeoutOrNull(1800L) { db.collection("supervisors").whereEqualTo("email", trimmedUser).limit(1).get().await() }
                if (byEmail != null && !byEmail.isEmpty) {
                    supDoc = byEmail.documents[0]
                } else {
                    val byName = withTimeoutOrNull(1800L) { db.collection("supervisors").whereEqualTo("name", trimmedUser).limit(1).get().await() }
                    if (byName != null && !byName.isEmpty) {
                        supDoc = byName.documents[0]
                    }
                }
            }
            if (supDoc != null && supDoc.exists()) {
                val storedPass = supDoc.getString("passcodeHash")?.takeIf { it.isNotBlank() }
                    ?: supDoc.getString("passcode")
                    ?: ""
                val fieldName = if (!supDoc.getString("passcodeHash").isNullOrBlank()) "passcodeHash" else "passcode"
                if (AdminCredentialsVault.verifyAndMigrate(supDoc.reference, trimmedPass, storedPass, fieldName)) {
                    val r = (supDoc.getString("role") ?: "SUPERVISOR").uppercase().trim()
                    return when {
                        r.contains("OWNER") || r == "MAIN_ADMIN" || r == "SUPER_ADMIN" -> "OWNER"
                        r == "ADMIN" -> "ADMIN"
                        else -> "SUPERVISOR"
                    }
                }
            }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            android.util.Log.w("AdminSecurityManager", "Supervisors query skipped: ${e.message}")
        }

        // 6.ب: فحص جدول admin_users
        try {
            var adminQuery = withTimeoutOrNull(1800L) { db.collection("admin_users").whereEqualTo("email", trimmedUser).limit(1).get().await() }
            if (adminQuery == null || adminQuery.isEmpty) {
                adminQuery = withTimeoutOrNull(1800L) { db.collection("admin_users").whereEqualTo("username", trimmedUser).limit(1).get().await() }
            }
            if (adminQuery != null && !adminQuery.isEmpty) {
                val doc = adminQuery.documents[0]
                val storedPass = doc.getString("passwordHash") ?: doc.getString("password") ?: doc.getString("passcode") ?: ""
                val role = (doc.getString("role") ?: "ADMIN").uppercase().trim()
                val fieldName = if (doc.contains("passwordHash")) "passwordHash" else "password"
                if (AdminCredentialsVault.verifyAndMigrate(doc.reference, trimmedPass, storedPass, fieldName)) {
                    return if (role.contains("OWNER") || role == "SUPER_ADMIN" || role == "MAIN_ADMIN") "OWNER" else "ADMIN"
                }
            }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            android.util.Log.w("AdminSecurityManager", "admin_users query skipped: ${e.message}")
        }

        // 6.ج: فحص جدول admins
        try {
            var adminsQuery = withTimeoutOrNull(1800L) { db.collection("admins").whereEqualTo("email", trimmedUser).limit(1).get().await() }
            if (adminsQuery == null || adminsQuery.isEmpty) {
                adminsQuery = withTimeoutOrNull(1800L) { db.collection("admins").whereEqualTo("username", trimmedUser).limit(1).get().await() }
            }
            if (adminsQuery != null && !adminsQuery.isEmpty) {
                val doc = adminsQuery.documents[0]
                val storedPass = doc.getString("passwordHash") ?: doc.getString("password") ?: doc.getString("passcode") ?: ""
                val role = (doc.getString("role") ?: "ADMIN").uppercase().trim()
                val fieldName = if (doc.contains("passwordHash")) "passwordHash" else "password"
                if (AdminCredentialsVault.verifyAndMigrate(doc.reference, trimmedPass, storedPass, fieldName)) {
                    return if (role.contains("OWNER") || role == "SUPER_ADMIN" || role == "MAIN_ADMIN") "OWNER" else "ADMIN"
                }
            }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            android.util.Log.w("AdminSecurityManager", "admins query skipped: ${e.message}")
        }

        return fallbackAuthRole
    }

    suspend fun isOwner(username: String, passwordAttempt: String, settings: AdminSettingsEntity? = null): Boolean {
        return verifyCredentials(username, passwordAttempt, settings, preferredRole = "OWNER") == "OWNER"
    }

    suspend fun isAdmin(username: String, passwordAttempt: String, settings: AdminSettingsEntity? = null): Boolean {
        val role = verifyCredentials(username, passwordAttempt, settings, preferredRole = "ADMIN")
        return role == "ADMIN" || role == "OWNER"
    }

    suspend fun isSupervisor(username: String, passwordAttempt: String, settings: AdminSettingsEntity? = null): Boolean {
        val role = verifyCredentials(username, passwordAttempt, settings)
        return role == "SUPERVISOR" || role == "ADMIN" || role == "OWNER"
    }

    fun hasOwnerPermission(role: String): Boolean {
        val normalized = role.uppercase().trim()
        return normalized == "OWNER" || normalized == "SUPER_ADMIN" || normalized == "MAIN_ADMIN"
    }

    fun hasAdminPermission(role: String): Boolean {
        val normalized = role.uppercase().trim()
        return hasOwnerPermission(normalized) || normalized == "ADMIN"
    }

    fun hasSupervisorPermission(role: String): Boolean {
        val normalized = role.uppercase().trim()
        return hasAdminPermission(normalized) || normalized == "SUPERVISOR"
    }

    suspend fun getCustomRoles(): List<String> {
        return try {
            val snapshot = FirebaseFirestore.getInstance()
                .collection("settings")
                .document("roles")
                .get()
                .await()
            @Suppress("UNCHECKED_CAST")
            val roles = snapshot.get("roles") as? List<String> ?: emptyList()
            if (roles.isNotEmpty()) roles else listOf("OWNER", "SUPER_ADMIN", "ADMIN", "SUPERVISOR", "GUEST")
        } catch (e: Exception) {
            listOf("OWNER", "SUPER_ADMIN", "ADMIN", "SUPERVISOR", "GUEST")
        }
    }

    fun fromRoleString(roleStr: String): AdminRole {
        return when (roleStr.uppercase().trim()) {
            "OWNER", "MAIN_ADMIN" -> AdminRole.OWNER
            "SUPER_ADMIN" -> AdminRole.SUPER_ADMIN
            "ADMIN" -> AdminRole.ADMIN
            "SUPERVISOR", "SUPPORT", "AUDITOR", "OPERATIONS" -> AdminRole.SUPERVISOR
            else -> AdminRole.GUEST
        }
    }

    /**
     * 🔑 استدعاء Cloud Function "setupInitialAdminClaims" لضبط Custom Claims
     * للمالك والأدمن عبر getUserByEmail في السحابة
     */
    suspend fun setupInitialAdminClaims(secret: String = ""): Map<*, *>? {
        return try {
            val functions = com.google.firebase.functions.FirebaseFunctions.getInstance()
            val payload = if (secret.isNotBlank()) mapOf("secret" to secret) else emptyMap<String, Any>()
            val result = functions.getHttpsCallable("setupInitialAdminClaims").call(payload).await()
            val user = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser
            try {
                user?.getIdToken(true)?.await()
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                android.util.Log.w("AdminSecurityManager", "Token refresh skipped: ${e.message}")
            }
            result.data as? Map<*, *>
        } catch (e: Exception) {
            null
        }
    }
}
