package com.serviseyem.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.serviseyem.data.JobEntity
import com.serviseyem.data.JobApplicationEntity
import com.serviseyem.ui.helpers.AppState
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

class JobManagementViewModel @Inject constructor(
    val appState: AppState,
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) : ViewModel() {

    val crud = AdminCrudOperations(db)

    val _jobs: MutableStateFlow<List<JobEntity>> get() = appState._jobs
    val jobs: StateFlow<List<JobEntity>> = _jobs.asStateFlow()

    val _jobApplications: MutableStateFlow<List<JobApplicationEntity>> get() = appState._jobApplications
    val jobApplications: StateFlow<List<JobApplicationEntity>> = _jobApplications.asStateFlow()

    var onTriggerNotification: ((String) -> Unit)? = null

    private fun updateLocalJob(jobId: String, transform: (JobEntity) -> JobEntity) {
        _jobs.value = _jobs.value.map { if (it.id == jobId) transform(it) else it }
    }

    fun saveJob(job: JobEntity) {
        val targetId = job.id.ifBlank { java.util.UUID.randomUUID().toString() }
        val finalJob = job.copy(id = targetId, updatedAt = System.currentTimeMillis())
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                crud.saveEntity("jobs", targetId, finalJob,
                    onSuccess = {
                        val current = _jobs.value
                        _jobs.value = if (current.any { it.id == targetId }) {
                            current.map { if (it.id == targetId) finalJob else it }
                        } else {
                            listOf(finalJob) + current
                        }
                        onTriggerNotification?.invoke("✅ تم حفظ الوظيفة بنجاح")
                    },
                    onError = { onTriggerNotification?.invoke("❌ فشل حفظ الوظيفة: ${it.message}") }
                )
            }
        }
    }

    fun deleteJob(jobId: String) {
        viewModelScope.launch {
            crud.deleteEntity("jobs", jobId, softDelete = true,
                onSuccess = {
                    updateLocalJob(jobId) { it.copy(isDeleted = true, updatedAt = System.currentTimeMillis()) }
                    onTriggerNotification?.invoke("🗑️ تم نقل الوظيفة للمهملات")
                },
                onError = { onTriggerNotification?.invoke("❌ فشل الحذف: ${it.message}") }
            )
        }
    }

    fun restoreJob(jobId: String) {
        viewModelScope.launch {
            crud.updateFields("jobs", jobId, mapOf("isDeleted" to false, "deletedAt" to null),
                onSuccess = {
                    updateLocalJob(jobId) { it.copy(isDeleted = false, updatedAt = System.currentTimeMillis()) }
                    onTriggerNotification?.invoke("♻️ تم استعادة الوظيفة بنجاح")
                },
                onError = { onTriggerNotification?.invoke("❌ فشل استعادة الوظيفة: ${it.message}") }
            )
        }
    }

    fun deleteJobPermanently(jobId: String) {
        viewModelScope.launch {
            crud.deleteEntity("jobs", jobId, softDelete = false,
                onSuccess = {
                    _jobs.value = _jobs.value.filterNot { it.id == jobId }
                    onTriggerNotification?.invoke("🗑️ تم حذف الوظيفة نهائياً")
                },
                onError = { onTriggerNotification?.invoke("❌ فشل الحذف النهائي: ${it.message}") }
            )
        }
    }

    fun setJobApproved(jobId: String, isApproved: Boolean) {
        viewModelScope.launch {
            crud.toggleEntityStatus("jobs", jobId, "isApproved", isApproved,
                onSuccess = {
                    updateLocalJob(jobId) { it.copy(isApproved = isApproved, updatedAt = System.currentTimeMillis()) }
                },
                onError = { onTriggerNotification?.invoke("❌ فشل تحديث حالة الموافقة: ${it.message}") }
            )
        }
    }

    fun setJobBlocked(jobId: String, isBlocked: Boolean, reason: String = "") {
        viewModelScope.launch {
            crud.updateFields("jobs", jobId, mapOf("isBlocked" to isBlocked, "blockReason" to reason),
                onSuccess = {
                    updateLocalJob(jobId) { it.copy(isBlocked = isBlocked, blockReason = reason, updatedAt = System.currentTimeMillis()) }
                },
                onError = { onTriggerNotification?.invoke("❌ فشل تحديث حالة الحظر: ${it.message}") }
            )
        }
    }

    fun setJobPinned(jobId: String, isPinned: Boolean) {
        viewModelScope.launch {
            crud.toggleEntityStatus("jobs", jobId, "isPinned", isPinned,
                onSuccess = {
                    updateLocalJob(jobId) { it.copy(isPinned = isPinned, updatedAt = System.currentTimeMillis()) }
                },
                onError = { onTriggerNotification?.invoke("❌ فشل تحديث التثبيت: ${it.message}") }
            )
        }
    }

    fun setJobVip(jobId: String, isVip: Boolean) {
        viewModelScope.launch {
            crud.toggleEntityStatus("jobs", jobId, "isVip", isVip,
                onSuccess = {
                    updateLocalJob(jobId) { it.copy(isVip = isVip, updatedAt = System.currentTimeMillis()) }
                },
                onError = { onTriggerNotification?.invoke("❌ فشل تحديث VIP: ${it.message}") }
            )
        }
    }

    fun setJobChatDisabled(jobId: String, isDisabled: Boolean) {
        viewModelScope.launch {
            crud.toggleEntityStatus("jobs", jobId, "isChatDisabled", isDisabled,
                onSuccess = {
                    updateLocalJob(jobId) { it.copy(isChatDisabled = isDisabled, updatedAt = System.currentTimeMillis()) }
                },
                onError = { onTriggerNotification?.invoke("❌ فشل تحديث الدردشة: ${it.message}") }
            )
        }
    }

    fun submitJobApplication(application: JobApplicationEntity) {
        val targetId = application.id.ifBlank { java.util.UUID.randomUUID().toString() }
        val finalApp = if (application.id.isBlank()) application.copy(id = targetId) else application
        viewModelScope.launch {
            crud.saveEntity("job_applications", targetId, finalApp,
                onSuccess = {
                    val current = _jobApplications.value
                    _jobApplications.value = if (current.any { it.id == targetId }) {
                        current.map { if (it.id == targetId) finalApp else it }
                    } else {
                        listOf(finalApp) + current
                    }
                    onTriggerNotification?.invoke("📨 تم تقديم طلب التوظيف بنجاح")
                },
                onError = { onTriggerNotification?.invoke("❌ فشل التقديم: ${it.message}") }
            )
        }
    }

    fun updateJobApplicationStatus(appId: String, status: String, reason: String = "") {
        viewModelScope.launch {
            crud.updateFields("job_applications", appId, mapOf("status" to status, "statusReason" to reason, "rejectionReason" to reason),
                onSuccess = {
                    _jobApplications.value = _jobApplications.value.map {
                        if (it.id == appId) it.copy(status = status, rejectionReason = reason) else it
                    }
                    onTriggerNotification?.invoke("تم تحديث حالة طلب التوظيف إلى $status")
                },
                onError = { onTriggerNotification?.invoke("❌ فشل تحديث طلب التوظيف: ${it.message}") }
            )
        }
    }

    fun acceptJobApplication(appId: String) {
        updateJobApplicationStatus(appId, "ACCEPTED")
    }

    fun rejectJobApplication(appId: String, reason: String) {
        updateJobApplicationStatus(appId, "REJECTED", reason)
    }

    fun deleteJobApplication(appId: String) {
        viewModelScope.launch {
            crud.deleteEntity("job_applications", appId, softDelete = false,
                onSuccess = {
                    _jobApplications.value = _jobApplications.value.filterNot { it.id == appId }
                    onTriggerNotification?.invoke("🗑️ تم حذف طلب التوظيف")
                },
                onError = { onTriggerNotification?.invoke("❌ فشل حذف طلب التوظيف: ${it.message}") }
            )
        }
    }
}
