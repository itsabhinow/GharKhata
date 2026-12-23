package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.core.Formatters
import com.example.core.LocalAppStrings
import com.example.data.*
import com.example.ui.theme.financialColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddTransactionSheet(
    initialType: TransactionType,
    startWithVoice: Boolean,
    editing: Transaction?,
    accounts: List<Account>,
    members: List<FamilyMember>,
    categories: List<Category>,
    onDismiss: () -> Unit,
    onSave: (Transaction, String?) -> Unit,
) {
    val s = LocalAppStrings.current
    val fin = MaterialTheme.financialColors
    val context = LocalContext.current

    var txType by remember {
        mutableStateOf(
            if (editing != null) safeEnum(editing.type, initialType) else initialType
        )
    }
    var title by remember { mutableStateOf(editing?.title ?: "") }
    var amountText by remember { mutableStateOf(if (editing != null && editing.amount > 0) editing.amount.toString().removeSuffix(".0") else "") }
    var selectedCategory by remember {
        mutableStateOf(
            categories.firstOrNull { it.id == editing?.categoryId || it.nameEn == editing?.categoryName }
                ?: categories.firstOrNull { it.type == txType.name }
        )
    }
    var subcategory by remember { mutableStateOf(editing?.subcategory ?: "") }
    var selectedAccount by remember {
        mutableStateOf(accounts.firstOrNull { it.id == editing?.accountId } ?: accounts.firstOrNull())
    }
    var selectedToAccount by remember {
        mutableStateOf(
            accounts.firstOrNull { it.id == editing?.toAccountId }
                ?: accounts.firstOrNull { it.id != selectedAccount?.id }
        )
    }
    var selectedMember by remember {
        mutableStateOf(members.firstOrNull { it.id == editing?.memberId } ?: members.firstOrNull())
    }
    var paymentMethod by remember {
        mutableStateOf(if (editing != null) safeEnum(editing.paymentMethod, PaymentMethod.UPI) else PaymentMethod.UPI)
    }
    var txDateMillis by remember { mutableStateOf(editing?.txDateMillis?.takeIf { it > 0 } ?: System.currentTimeMillis()) }
    var partyName by remember { mutableStateOf(editing?.partyName ?: "") }
    var description by remember { mutableStateOf(editing?.description ?: "") }
    var notes by remember { mutableStateOf(editing?.notes ?: "") }
    var receiptUri by remember { mutableStateOf(editing?.receiptUri ?: "") }
    var validationError by remember { mutableStateOf<String?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }

    // Voice Entry via Android SpeechRecognizer (on-device)
    var isListening by remember { mutableStateOf(false) }
    var voiceStatus by remember { mutableStateOf<String?>(null) }

    val speechRecognizer = remember(context) {
        if (SpeechRecognizer.isRecognitionAvailable(context)) SpeechRecognizer.createSpeechRecognizer(context) else null
    }
    DisposableEffect(speechRecognizer) {
        onDispose { speechRecognizer?.destroy() }
    }

    fun beginVoiceListening() {
        val sr = speechRecognizer ?: run {
            voiceStatus = if (s.isHindi) "इस डिवाइस पर वॉइस उपलब्ध नहीं है" else "Speech recognition unavailable on this device"
            return
        }
        sr.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { isListening = true; voiceStatus = s.voiceListening }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { isListening = false }
            override fun onError(error: Int) {
                isListening = false
                voiceStatus = if (s.isHindi) "पुनः बोलें (त्रुटि $error)" else "Could not hear clearly. Try again."
            }
            override fun onResults(results: Bundle?) {
                isListening = false
                val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!spoken.isNullOrBlank()) {
                    val parsed = Formatters.parseVoiceEntry(spoken)
                    title = parsed.title
                    if (parsed.amount != null) amountText = parsed.amount.toString().removeSuffix(".0")
                    txType = if (parsed.isIncome) TransactionType.INCOME else TransactionType.EXPENSE
                    val matchedCat = categories.firstOrNull {
                        it.type == txType.name &&
                            (parsed.title.contains(it.nameEn.split(" ").first(), ignoreCase = true) ||
                                parsed.title.contains(it.nameHi.split(" ").first(), ignoreCase = true))
                    }
                    if (matchedCat != null) selectedCategory = matchedCat
                    voiceStatus = "\"$spoken\""
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (s.isHindi) "hi-IN" else "en-IN")
        }
        sr.startListening(intent)
    }

    val micPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) beginVoiceListening()
        else voiceStatus = if (s.isHindi) "माइक्रोफ़ोन अनुमति आवश्यक है" else "Microphone permission required for voice entry"
    }

    LaunchedEffect(startWithVoice) {
        if (startWithVoice) {
            val hasPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
            if (hasPerm) beginVoiceListening() else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    // Zero-permission Photo Picker for receipts (Google Play Policy compliant!)
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) receiptUri = uri.toString()
    }

    val filteredCategories = remember(categories, txType) {
        categories.filter { it.type == txType.name }.sortedByDescending { it.favorite }
    }
    LaunchedEffect(txType) {
        if (selectedCategory?.type != txType.name) {
            selectedCategory = filteredCategories.firstOrNull()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Header + Voice button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = when {
                        editing != null -> "${s.edit} ${s.navTransactions}"
                        txType == TransactionType.INCOME -> s.addIncome
                        txType == TransactionType.TRANSFER -> s.transfer
                        else -> s.addExpense
                    },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                FilledTonalIconButton(
                    onClick = {
                        val hasPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                        if (hasPerm) beginVoiceListening() else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    },
                    modifier = Modifier.testTag("tx_voice_entry_button"),
                ) {
                    Icon(
                        if (isListening) Icons.Rounded.GraphicEq else Icons.Rounded.Mic,
                        contentDescription = s.voiceEntry,
                        tint = if (isListening) fin.expense else MaterialTheme.colorScheme.secondary,
                    )
                }
            }

            if (voiceStatus != null) {
                Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth()) {
                    Text(voiceStatus!!, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
                }
            }

            // Type Segmented Chips
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    TransactionType.EXPENSE to s.expense,
                    TransactionType.INCOME to s.income,
                    TransactionType.TRANSFER to s.transferLabel,
                ).forEach { (type, label) ->
                    val selected = txType == type
                    FilterChip(
                        selected = selected,
                        onClick = { txType = type },
                        label = { Text(label, fontWeight = FontWeight.SemiBold) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            if (txType == TransactionType.TRANSFER) {
                Text(
                    text = s.internalTransferNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = fin.transfer,
                )
            }

            // Amount
            OutlinedTextField(
                value = amountText,
                onValueChange = { if (it.matches(Regex("""^\d*\.?\d{0,2}$"""))) amountText = it },
                label = { Text(s.amount) },
                prefix = { Text("₹ ", fontWeight = FontWeight.Bold) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("tx_amount_input"),
            )

            // Title
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text(s.title) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("tx_title_input"),
            )

            // Categories (favorites first)
            if (txType != TransactionType.TRANSFER) {
                Text(s.category, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(filteredCategories, key = { it.id }) { cat ->
                        FilterChip(
                            selected = selectedCategory?.id == cat.id,
                            onClick = { selectedCategory = cat; subcategory = "" },
                            leadingIcon = if (cat.favorite) {
                                { Icon(Icons.Rounded.Star, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else null,
                            label = { Text(cat.displayName(s.isHindi)) },
                        )
                    }
                }
                val subs = selectedCategory?.subcategories.orEmpty()
                if (subs.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(subs) { sub ->
                            SuggestionChip(
                                onClick = { subcategory = sub },
                                label = { Text(sub) },
                                colors = if (subcategory == sub) {
                                    SuggestionChipDefaults.suggestionChipColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                                } else SuggestionChipDefaults.suggestionChipColors(),
                            )
                        }
                    }
                }
            }

            // Accounts
            SimpleSelectorRow(
                label = s.account,
                selected = selectedAccount?.name ?: "Select Account",
                items = accounts.map { it to it.name },
                onSelect = { selectedAccount = it },
            )
            if (txType == TransactionType.TRANSFER) {
                SimpleSelectorRow(
                    label = s.toAccount,
                    selected = selectedToAccount?.name ?: "Select Destination",
                    items = accounts.filter { it.id != selectedAccount?.id }.map { it to it.name },
                    onSelect = { selectedToAccount = it },
                )
            }

            // Family Member & Payment Method
            SimpleSelectorRow(
                label = s.familyMember,
                selected = selectedMember?.name ?: "Self",
                items = members.map { it to "${it.name} (${it.relationship})" },
                onSelect = { selectedMember = it },
            )
            SimpleSelectorRow(
                label = s.paymentMethod,
                selected = if (s.isHindi) paymentMethod.labelHi else paymentMethod.labelEn,
                items = PaymentMethod.entries.map { it to if (s.isHindi) it.labelHi else it.labelEn },
                onSelect = { paymentMethod = it },
            )

            // Date row
            OutlinedButton(
                onClick = { showDatePicker = true },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("${s.date}: ${Formatters.dateMedium(txDateMillis)}")
            }

            if (txType != TransactionType.TRANSFER) {
                OutlinedTextField(
                    value = partyName,
                    onValueChange = { partyName = it },
                    label = { Text(s.paidByOrFrom) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text(s.description) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text(s.notes) },
                maxLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )

            // Receipt Photo Picker
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.testTag("attach_receipt_button"),
                ) {
                    Icon(Icons.Rounded.AttachFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (receiptUri.isNotBlank()) s.receiptAttached else s.attachReceipt)
                }
                if (receiptUri.isNotBlank()) {
                    AsyncImage(
                        model = receiptUri,
                        contentDescription = "Attached receipt photo",
                        modifier = Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)),
                        contentScale = ContentScale.Crop,
                    )
                }
            }

            if (validationError != null) {
                Text(validationError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            // Save button
            Button(
                onClick = {
                    val amt = amountText.toDoubleOrNull()
                    if (amt == null || amt <= 0.0) {
                        validationError = if (s.isHindi) "कृपया मान्य राशि दर्ज करें" else "Please enter a valid amount > 0"
                        return@Button
                    }
                    val acc = selectedAccount
                    if (acc == null) {
                        validationError = if (s.isHindi) "कृपया खाता चुनें" else "Please select an account"
                        return@Button
                    }
                    if (txType == TransactionType.TRANSFER && (selectedToAccount == null || selectedToAccount?.id == acc.id)) {
                        validationError = if (s.isHindi) "अलग लक्ष्य खाता चुनें" else "Please select a different destination account"
                        return@Button
                    }
                    val finalTitle = title.trim().ifBlank {
                        if (txType == TransactionType.TRANSFER) "${acc.name} → ${selectedToAccount?.name ?: ""}"
                        else selectedCategory?.displayName(s.isHindi) ?: txType.name
                    }
                    val mem = selectedMember
                    val cat = selectedCategory
                    val tx = Transaction(
                        title = finalTitle,
                        amount = amt,
                        type = txType.name,
                        categoryId = if (txType == TransactionType.TRANSFER) "transfer" else (cat?.id ?: "other"),
                        categoryName = if (txType == TransactionType.TRANSFER) "Internal Transfer" else (cat?.nameEn ?: "Other"),
                        subcategory = subcategory,
                        accountId = acc.id,
                        accountName = acc.name,
                        toAccountId = if (txType == TransactionType.TRANSFER) (selectedToAccount?.id ?: "") else "",
                        toAccountName = if (txType == TransactionType.TRANSFER) (selectedToAccount?.name ?: "") else "",
                        memberId = mem?.id ?: "self",
                        memberName = mem?.name ?: "Family",
                        paymentMethod = paymentMethod.name,
                        txDateMillis = txDateMillis,
                        partyName = partyName.trim(),
                        description = description.trim(),
                        notes = notes.trim(),
                        receiptUri = receiptUri,
                        sampleRecord = false,
                    )
                    onSave(tx, editing?.id)
                },
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("tx_save_button"),
                shape = MaterialTheme.shapes.medium,
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(s.save, style = MaterialTheme.typography.labelLarge)
            }
        }
    }

    if (showDatePicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = txDateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { txDateMillis = it }
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text(s.cancel) } },
        ) { DatePicker(state = state) }
    }
}

@Composable
private fun <T> SimpleSelectorRow(
    label: String,
    selected: String,
    items: List<Pair<T, String>>,
    onSelect: (T) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Surface(
        onClick = { expanded = true },
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(selected, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Icon(Icons.Rounded.ArrowDropDown, contentDescription = null)
                }
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                items.forEach { (value, text) ->
                    DropdownMenuItem(text = { Text(text) }, onClick = { onSelect(value); expanded = false })
                }
            }
        }
    }
}
