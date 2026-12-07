package com.asxar.password.autofill

import android.app.PendingIntent
import android.app.assist.AssistStructure
import android.content.Intent
import android.os.CancellationSignal
import android.service.autofill.AutofillService
import android.service.autofill.Dataset
import android.service.autofill.FillCallback
import android.service.autofill.FillRequest
import android.service.autofill.FillResponse
import android.service.autofill.SaveCallback
import android.service.autofill.SaveInfo
import android.service.autofill.SaveRequest
import android.view.View
import android.view.autofill.AutofillId
import android.view.autofill.AutofillValue
import android.widget.RemoteViews

data class ParsedFormIds(
    val usernameId: AutofillId? = null,
    val passwordId: AutofillId? = null,
    val packageOrDomain: String? = null
)

/**
 * Native Android AutofillService for ASXAR PASSWORD.
 * Users must explicitly enable ASXAR PASSWORD in Android System Settings -> Autofill service.
 * Never silently reads fields outside user-initiated autofill/save requests.
 */
class AsxarAutofillService : AutofillService() {

    override fun onFillRequest(
        request: FillRequest,
        cancellationSignal: CancellationSignal,
        callback: FillCallback
    ) {
        val structure = request.fillContexts.lastOrNull()?.structure ?: run {
            callback.onSuccess(null)
            return
        }

        val parsed = parseAssistStructure(structure)
        val usernameId = parsed.usernameId
        val passwordId = parsed.passwordId

        if (usernameId == null && passwordId == null) {
            callback.onSuccess(null)
            return
        }

        val authIntent = Intent(this, AutofillAuthActivity::class.java).apply {
            putExtra("target_domain", parsed.packageOrDomain ?: "")
            usernameId?.let { putExtra("username_id", it) }
            passwordId?.let { putExtra("password_id", it) }
        }

        val pendingIntent = PendingIntent.getActivity(
            this,
            1001,
            authIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        )

        val presentation = RemoteViews(packageName, android.R.layout.simple_list_item_1).apply {
            setTextViewText(android.R.id.text1, "Unlock ASXAR PASSWORD to autofill")
        }

        val datasetBuilder = Dataset.Builder(presentation)
            .setAuthentication(pendingIntent.intentSender)

        usernameId?.let { datasetBuilder.setValue(it, AutofillValue.forText("")) }
        passwordId?.let { datasetBuilder.setValue(it, AutofillValue.forText("")) }

        val responseBuilder = FillResponse.Builder()
            .addDataset(datasetBuilder.build())

        if (passwordId != null) {
            val saveIds = listOfNotNull(usernameId, passwordId).toTypedArray()
            val saveInfo = SaveInfo.Builder(
                SaveInfo.SAVE_DATA_TYPE_PASSWORD or SaveInfo.SAVE_DATA_TYPE_USERNAME,
                saveIds
            ).build()
            responseBuilder.setSaveInfo(saveInfo)
        }

        callback.onSuccess(responseBuilder.build())
    }

    override fun onSaveRequest(request: SaveRequest, callback: SaveCallback) {
        val structure = request.fillContexts.lastOrNull()?.structure ?: run {
            callback.onFailure("No form structure available to save.")
            return
        }
        val parsed = parseAssistStructure(structure)
        if (parsed.passwordId == null) {
            callback.onFailure("No password field detected.")
            return
        }
        // Launch explicit confirmation UI to encrypt & persist in local vault
        val saveIntent = Intent(this, AutofillAuthActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra("mode", "save")
            putExtra("target_domain", parsed.packageOrDomain ?: "")
        }
        startActivity(saveIntent)
        callback.onSuccess()
    }

    private fun parseAssistStructure(structure: AssistStructure): ParsedFormIds {
        var usernameId: AutofillId? = null
        var passwordId: AutofillId? = null
        var domainOrPackage: String? = structure.activityComponent?.packageName

        for (i in 0 until structure.windowNodeCount) {
            val root = structure.getWindowNodeAt(i).rootViewNode ?: continue
            val stack = ArrayDeque<AssistStructure.ViewNode>()
            stack.add(root)
            while (stack.isNotEmpty()) {
                val node = stack.removeFirst()
                if (!node.webDomain.isNullOrBlank()) {
                    domainOrPackage = node.webDomain
                }
                val hints = node.autofillHints?.map { it.lowercase() } ?: emptyList()
                val hintText = node.hint?.lowercase() ?: ""
                if (hints.contains(View.AUTOFILL_HINT_PASSWORD) || hintText.contains("password")) {
                    passwordId = passwordId ?: node.autofillId
                } else if (
                    hints.contains(View.AUTOFILL_HINT_USERNAME) ||
                    hints.contains(View.AUTOFILL_HINT_EMAIL_ADDRESS) ||
                    hintText.contains("email") ||
                    hintText.contains("user")
                ) {
                    usernameId = usernameId ?: node.autofillId
                }
                for (c in 0 until node.childCount) {
                    stack.add(node.getChildAt(c))
                }
            }
        }
        return ParsedFormIds(usernameId, passwordId, domainOrPackage)
    }
}
