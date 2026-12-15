package app.saakshi.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.saakshi.core.AppLanguage
import app.saakshi.core.BloodGroup
import app.saakshi.core.EmergencyContact
import app.saakshi.core.RiderProfile
import app.saakshi.ui.theme.SaakshiBlack
import app.saakshi.ui.theme.SaakshiBorder
import app.saakshi.ui.theme.SaakshiMutedText
import app.saakshi.ui.theme.SaakshiRed
import app.saakshi.ui.theme.SaakshiSurface
import app.saakshi.ui.theme.SaakshiWhite
import app.saakshi.ui.theme.SaakshiYellow

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    initialProfile: RiderProfile,
    onSaveProfile: (RiderProfile) -> Unit,
) {
    var name by remember { mutableStateOf(initialProfile.name) }
    var bloodGroup by remember { mutableStateOf(initialProfile.bloodGroup) }
    var allergies by remember { mutableStateOf(initialProfile.allergies) }
    var preferredLanguage by remember { mutableStateOf(initialProfile.preferredLanguage) }
    var consentAccepted by remember { mutableStateOf(initialProfile.consentAccepted) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val contacts = remember {
        mutableStateListOf<EmergencyContact>().apply {
            if (initialProfile.emergencyContacts.isNotEmpty()) {
                addAll(initialProfile.emergencyContacts.take(RiderProfile.MAX_EMERGENCY_CONTACTS))
            } else {
                add(EmergencyContact(name = "", phone = ""))
            }
        }
    }

    LaunchedEffect(initialProfile) {
        if (name.isBlank() && initialProfile.name.isNotBlank()) {
            name = initialProfile.name
            bloodGroup = initialProfile.bloodGroup
            allergies = initialProfile.allergies
            preferredLanguage = initialProfile.preferredLanguage
            consentAccepted = initialProfile.consentAccepted
            if (initialProfile.emergencyContacts.isNotEmpty()) {
                contacts.clear()
                contacts.addAll(initialProfile.emergencyContacts.take(RiderProfile.MAX_EMERGENCY_CONTACTS))
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SaakshiBlack)
            .systemBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Text(
            text = "SAAKSHI SETUP",
            style = MaterialTheme.typography.headlineLarge,
            color = SaakshiYellow,
        )
        Text(
            text = "Offline rider crash beacon, bystander first-aid guide, and tamper-evident rescue log.",
            style = MaterialTheme.typography.bodyLarge,
            color = SaakshiMutedText,
        )

        SaakshiTextField(
            label = "Rider full name *",
            value = name,
            onValueChange = { name = it },
            placeholder = "e.g. Aarav Reddy",
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Blood group",
                style = MaterialTheme.typography.titleMedium,
                color = SaakshiWhite,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                BloodGroup.entries.forEach { group ->
                    val selected = group == bloodGroup
                    FilterChip(
                        selected = selected,
                        onClick = { bloodGroup = group },
                        label = {
                            Text(
                                text = group.label,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Bold,
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = SaakshiYellow,
                            selectedLabelColor = SaakshiBlack,
                            containerColor = SaakshiSurface,
                            labelColor = SaakshiWhite,
                        ),
                    )
                }
            }
        }

        SaakshiTextField(
            label = "Medical allergies (optional)",
            value = allergies,
            onValueChange = { allergies = it },
            placeholder = "e.g. Penicillin, none",
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Preferred spoken language",
                style = MaterialTheme.typography.titleMedium,
                color = SaakshiWhite,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AppLanguage.entries.forEach { lang ->
                    val selected = lang == preferredLanguage
                    FilterChip(
                        selected = selected,
                        onClick = { preferredLanguage = lang },
                        label = {
                            Text(
                                text = lang.shortLabel,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Bold,
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = SaakshiYellow,
                            selectedLabelColor = SaakshiBlack,
                            containerColor = SaakshiSurface,
                            labelColor = SaakshiWhite,
                        ),
                    )
                }
            }
            Text(
                text = preferredLanguage.displayName,
                style = MaterialTheme.typography.bodyMedium,
                color = SaakshiMutedText,
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = "Emergency contacts (1 to 3) *",
                style = MaterialTheme.typography.titleMedium,
                color = SaakshiWhite,
            )
            contacts.forEachIndexed { index, contact ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SaakshiSurface,
                    border = BorderStroke(1.dp, SaakshiBorder),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Contact ${index + 1}",
                                style = MaterialTheme.typography.titleMedium,
                                color = SaakshiYellow,
                            )
                            if (contacts.size > 1) {
                                OutlinedButton(
                                    onClick = { contacts.removeAt(index) },
                                    border = BorderStroke(1.dp, SaakshiRed),
                                ) {
                                    Text("Remove", color = SaakshiWhite)
                                }
                            }
                        }
                        SaakshiTextField(
                            label = "Name",
                            value = contact.name,
                            onValueChange = { contacts[index] = contact.copy(name = it) },
                            placeholder = "e.g. Amma",
                        )
                        SaakshiTextField(
                            label = "Phone number",
                            value = contact.phone,
                            onValueChange = { contacts[index] = contact.copy(phone = it) },
                            placeholder = "+91 98765 43210",
                            keyboardType = KeyboardType.Phone,
                        )
                    }
                }
            }

            if (contacts.size < RiderProfile.MAX_EMERGENCY_CONTACTS) {
                OutlinedButton(
                    onClick = { contacts.add(EmergencyContact(name = "", phone = "")) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    border = BorderStroke(1.dp, SaakshiYellow),
                ) {
                    Text(
                        text = "+ Add another contact",
                        style = MaterialTheme.typography.labelLarge,
                        color = SaakshiYellow,
                    )
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = SaakshiSurface,
            border = BorderStroke(2.dp, SaakshiYellow),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "HOW SAAKSHI WORKS (CONSENT)",
                    style = MaterialTheme.typography.titleMedium,
                    color = SaakshiYellow,
                )
                Text(
                    text = "• Everything runs offline on your phone. No accounts, no cloud upload, no tracking.\n" +
                        "• While riding, only accelerometer, gyroscope, and GPS run.\n" +
                        "• If a severe crash + stillness is detected, a 30-second cancellable alarm wakes over your lock screen.\n" +
                        "• If not cancelled, Saakshi flashes torch/screen, sounds a siren, sends an offline SMS with coordinates to your saved contacts, and opens 112 pre-dialled so a helper can tap Call.\n" +
                        "• First-aid steps are a prototype script and must be reviewed by a doctor before real use.\n" +
                        "• Proof of Rescue records support Rah-Veer verification by police and hospital; they do not file a claim automatically.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SaakshiWhite,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = consentAccepted,
                        onCheckedChange = { consentAccepted = it },
                        colors = CheckboxDefaults.colors(
                            checkedColor = SaakshiYellow,
                            uncheckedColor = SaakshiWhite,
                            checkmarkColor = SaakshiBlack,
                        ),
                    )
                    Text(
                        text = "I understand and consent to local emergency storage and alerts.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = SaakshiWhite,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
        }

        if (errorMessage != null) {
            Text(
                text = errorMessage!!,
                style = MaterialTheme.typography.bodyLarge,
                color = SaakshiYellow,
                fontWeight = FontWeight.Bold,
            )
        }

        Button(
            onClick = {
                val candidate = RiderProfile(
                    name = name.trim(),
                    bloodGroup = bloodGroup,
                    allergies = allergies.trim(),
                    emergencyContacts = contacts.toList(),
                    preferredLanguage = preferredLanguage,
                    consentAccepted = consentAccepted,
                    consentTimestampMs = if (consentAccepted) {
                        if (initialProfile.consentTimestampMs > 0L) initialProfile.consentTimestampMs
                        else System.currentTimeMillis()
                    } else 0L,
                )
                when {
                    candidate.name.isBlank() -> {
                        errorMessage = "Please enter the rider's name."
                    }
                    candidate.validContacts().isEmpty() -> {
                        errorMessage = "Please add at least one valid emergency contact (name + 7+ digit phone)."
                    }
                    !candidate.consentAccepted -> {
                        errorMessage = "Please read and accept the consent box to continue."
                    }
                    else -> {
                        errorMessage = null
                        onSaveProfile(candidate)
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = SaakshiYellow,
                contentColor = SaakshiBlack,
            ),
            shape = RoundedCornerShape(14.dp),
        ) {
            Text(
                text = "SAVE & CONTINUE",
                style = MaterialTheme.typography.titleLarge,
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun SaakshiTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    keyboardType: KeyboardType = KeyboardType.Text,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = SaakshiWhite,
        )
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyLarge,
                    color = SaakshiMutedText.copy(alpha = 0.7f),
                )
            },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = SaakshiWhite),
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = SaakshiYellow,
                unfocusedBorderColor = SaakshiBorder,
                focusedContainerColor = SaakshiSurface,
                unfocusedContainerColor = SaakshiSurface,
                cursorColor = SaakshiYellow,
            ),
        )
    }
}
