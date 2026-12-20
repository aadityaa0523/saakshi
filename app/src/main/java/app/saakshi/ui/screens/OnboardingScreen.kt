package app.saakshi.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.saakshi.core.*
import app.saakshi.ui.theme.*

@Composable
fun OnboardingScreen(initialProfile: RiderProfile, onSaveProfile: (RiderProfile) -> Unit) {
    var name by rememberSaveable { mutableStateOf(initialProfile.name) }
    var blood by rememberSaveable { mutableStateOf(initialProfile.bloodGroup) }
    var allergies by rememberSaveable { mutableStateOf(initialProfile.allergies) }
    var language by rememberSaveable { mutableStateOf(initialProfile.preferredLanguage) }
    var consent by rememberSaveable { mutableStateOf(false) }
    var names by rememberSaveable { mutableStateOf<List<String>>(ArrayList(initialProfile.emergencyContacts.map { it.name }.ifEmpty { listOf("") })) }
    var phones by rememberSaveable { mutableStateOf<List<String>>(ArrayList(initialProfile.emergencyContacts.map { it.phone }.ifEmpty { listOf("") })) }
    var error by remember { mutableStateOf("") }
    PhonePage {
        Kicker("RIDE SETUP")
        Text("Your safety plan", style = MaterialTheme.typography.headlineLarge, color = SaakshiWhite)
        Note("Choose someone who knows you and has agreed to receive possible crash alerts.")
        OutlinedTextField(name, { name = it.take(40) }, Modifier.fillMaxWidth(), label = { Text("Rider name") }, singleLine = true)
        Text("Guide language", color = SaakshiWhite)
        Languages(language) { language = it }
        names.indices.forEach { i ->
            Panel {
                Kicker("CONTACT ${i + 1} OF 3")
                OutlinedTextField(names[i], { value -> names = ArrayList(names).apply { set(i, value.take(40)) } },
                    Modifier.fillMaxWidth(), label = { Text("Contact name") }, singleLine = true)
                OutlinedTextField(phones[i], { value -> phones = ArrayList(phones).apply { set(i, value.take(24)) } },
                    Modifier.fillMaxWidth(), label = { Text("Mobile number") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
                if (names.size > 1) TextButton({
                    names = ArrayList(names).apply { removeAt(i) }
                    phones = ArrayList(phones).apply { removeAt(i) }
                }) { Text("Remove contact") }
            }
        }
        if (names.size < 3) Action("Add another contact") {
            names = ArrayList(names).apply { add("") }
            phones = ArrayList(phones).apply { add("") }
        }
        Panel {
            Kicker("OPTIONAL • SELF-REPORTED")
            Note("Details for the unlocked hospital view. Leave unknown information blank.")
            var expanded by remember { mutableStateOf(false) }
            Box {
                Action("Blood group · ${blood.label}") { expanded = true }
                DropdownMenu(expanded, { expanded = false }) {
                    BloodGroup.entries.forEach { choice ->
                        DropdownMenuItem(text = { Text(choice.label) }, onClick = { blood = choice; expanded = false })
                    }
                }
            }
            OutlinedTextField(allergies, { allergies = it.take(120) }, Modifier.fillMaxWidth(),
                label = { Text("Known allergies") }, singleLine = true)
        }
        Note("This prototype may miss crashes. After a 30-second countdown it sounds a siren, shows the incident location on the lock screen and can text your contacts if SMS is allowed. Someone still needs to call 112.")
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(consent, { consent = it })
            Note("I agree to local storage of my profile and incident records, lock-screen location display and alerts to these contacts.")
        }
        if (error.isNotBlank()) Note(error, SaakshiYellow)
        Action("Save plan", primary = true) {
            val contacts = names.indices.map { EmergencyContact(names[it].trim(), phones[it].trim()) }
            val candidate = RiderProfile(name.trim(), blood, allergies.trim(), contacts, language, consent, System.currentTimeMillis())
            error = when {
                name.isBlank() -> "Enter your name."
                contacts.any { !it.isValid() } -> "Check each name and mobile number. Use 10 Indian digits or include a country code."
                candidate.validContacts().size != contacts.size -> "Use a different number for each contact."
                !consent -> "Review the alert and storage details before saving."
                else -> { onSaveProfile(candidate); "" }
            }
        }
    }
}
