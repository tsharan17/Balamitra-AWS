package com.balamitra.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.balamitra.ui.state.BalamitraUiState
import com.balamitra.ui.state.BalamitraViewModel

/** "About this demo": what the app really does, in plain words. Every claim here is in the code. */
@Composable
fun EvaluatorTourDialog(
    state: BalamitraUiState,
    viewModel: BalamitraViewModel,
    onDismiss: () -> Unit
) {
    val points = listOf(
        "Voice" to "Android's built-in speech recogniser turns the worker's Telugu, Hindi or English note into text.",
        "Structured record" to "Online: the note is de-identified on this phone, then a cloud LLM on Amazon Bedrock (${state.cloudModelId.ifBlank { "Gemma 3 27B" }}) extracts foods, measurements and observations. Offline: a keyword rule-based fallback does it, and the result is labelled as such.",
        "Growth" to "Weight-for-age, height-for-age and weight-for-height z-scores are computed on the phone with the WHO Child Growth Standards 2006 LMS tables.",
        "Privacy" to "Child records stay in an encrypted database (SQLCipher, key in the Android Keystore). The cloud receives only <CHILD>, a random id, age in months, sex and de-identified text, and stores only centre-level counts. No Aadhaar, no photos.",
        "Data" to "All children in Demo mode are synthetic, made by a seeded generator. No real children or parents.",
        "Worker decides" to "Suggestions can be done, changed or skipped. The app never diagnoses."
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("About this demo", fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                points.forEach { (h, body) ->
                    Text(h, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text(body, fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        },
        confirmButton = { Button(onClick = onDismiss) { Text("Close") } }
    )
}
