package com.example.androidapp.pages.messagingpage

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.tooling.preview.Preview
data class SharedDocument(
    val id: Int,
    val name: String,
    val uploadedDate: String
)

val sampleDocuments = listOf(
    SharedDocument(1, "Medical_Info.pdf", "Oct 28"),
    SharedDocument(2, "Insurance_Card.png", "Oct 15"),
    SharedDocument(3, "Care_Plan.docx", "Sep 30")
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentShareSheet(
    documents: List<SharedDocument>,
    contactName: String,
    onDismiss: () -> Unit,
    onShare: (List<SharedDocument>) -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        DocumentShareContent(documents, contactName, onShare)
    }
}

@Composable
fun DocumentShareContent(
    documents: List<SharedDocument>,
    contactName: String,
    onShare: (List<SharedDocument>) -> Unit
) {
    var selectedIds by remember { mutableStateOf(setOf<Int>()) }

    Column(modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
        Text(
            "Share with $contactName",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Text("Choose from your recent uploads", style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(12.dp))

        if (documents.isEmpty()) {
            Text("You haven't uploaded any documents yet.")
        }

        LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
            items(documents, key = { it.id }) { doc ->
                val checked = doc.id in selectedIds
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            selectedIds = if (checked) selectedIds - doc.id else selectedIds + doc.id
                        }
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("📄", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(doc.name, fontWeight = FontWeight.Medium)
                        Text("Uploaded ${doc.uploadedDate}", style = MaterialTheme.typography.labelSmall)
                    }
                    Checkbox(checked = checked, onCheckedChange = null)
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Button(
            onClick = { onShare(documents.filter { it.id in selectedIds }) },
            enabled = selectedIds.isNotEmpty(),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (selectedIds.isEmpty()) "Select documents to share" else "Share ${selectedIds.size}")
        }
    }
}

@Preview(showBackground = true)
@Composable
fun DocumentShareContentPreview() {
    DocumentShareContent(documents = sampleDocuments, contactName = "Alex Chen", onShare = {})
}