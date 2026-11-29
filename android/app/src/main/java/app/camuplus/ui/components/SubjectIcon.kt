package app.camuplus.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Biotech
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.ElectricBolt
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Functions
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

private class SubjectKind(val icon: ImageVector, val color: Color, val keys: List<String>)

// Mid-tone colours that hold up on both the light and the dark canvas. Order matters: the first match wins,
// so specific phrases ("data structure", "lab") come before broad ones ("data", "physics").
private val kinds = listOf(
    SubjectKind(Icons.Rounded.Biotech, Color(0xFFE09A1A), listOf("lab", "laboratory", "workshop", "practical")),
    SubjectKind(Icons.Rounded.Code, Color(0xFF6366F1), listOf("programming", "coding", "python", "java", "data structure", "algorithm", "software", "computer", "web", "database", "operating system")),
    SubjectKind(Icons.Rounded.Psychology, Color(0xFFE0558F), listOf("machine learning", "deep learning", "artificial intelligence", "ai", "ml", "data", "analytics", "neural")),
    SubjectKind(Icons.Rounded.Functions, Color(0xFF3B82F6), listOf("math", "calculus", "statistics", "probability", "algebra", "discrete", "linear")),
    SubjectKind(Icons.Rounded.Memory, Color(0xFF0EA5E9), listOf("electronic", "circuit", "digital", "microprocessor", "embedded", "vlsi", "signal")),
    SubjectKind(Icons.Rounded.ElectricBolt, Color(0xFFD9A400), listOf("electrical", "power")),
    SubjectKind(Icons.Rounded.Science, Color(0xFF8B5CF6), listOf("physics", "mechanics", "quantum")),
    SubjectKind(Icons.Rounded.Science, Color(0xFF14A89A), listOf("chemistry", "chemical", "biology")),
    SubjectKind(Icons.Rounded.Palette, Color(0xFFF2762E), listOf("design", "ux", "ui", "art", "drawing", "graphics")),
    SubjectKind(Icons.Rounded.RecordVoiceOver, Color(0xFF06A3C4), listOf("communication", "english", "writing", "language", "speaking", "soft skill")),
    SubjectKind(Icons.Rounded.AccountBalance, Color(0xFF22A06B), listOf("finance", "accounting", "economics", "banking")),
    SubjectKind(Icons.AutoMirrored.Rounded.TrendingUp, Color(0xFF22A06B), listOf("business", "management", "marketing", "entrepreneur")),
    SubjectKind(Icons.Rounded.Gavel, Color(0xFFA9743F), listOf("law", "legal", "constitution", "ethics")),
    SubjectKind(Icons.Rounded.Eco, Color(0xFF3FA34D), listOf("environment", "ecology", "sustainab")),
    SubjectKind(Icons.Rounded.FitnessCenter, Color(0xFFE5484D), listOf("sport", "yoga", "physical", "fitness")),
)

private val fallback = SubjectKind(Icons.AutoMirrored.Rounded.MenuBook, Color(0xFF6B7FA0), emptyList())

private fun kindFor(name: String, code: String?): SubjectKind {
    val text = "$name ${code.orEmpty()}".lowercase()
    val words = text.split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() }
    fun matches(key: String) =
        if (' ' in key) key in text
        // Short keys must be whole words ("ai" shouldn't hit "maintenance"); longer ones match as word prefixes.
        else if (key.length <= 3) key in words
        else words.any { it.startsWith(key) }
    return kinds.firstOrNull { k -> k.keys.any(::matches) } ?: fallback
}

/** 36 dp tinted tile with an icon guessed from the subject's name. */
@Composable
fun SubjectIcon(name: String, code: String?, modifier: Modifier = Modifier) {
    val kind = remember(name, code) { kindFor(name, code) }
    Box(
        modifier
            .size(36.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(kind.color.copy(alpha = 0.15f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(kind.icon, contentDescription = null, tint = kind.color, modifier = Modifier.size(20.dp))
    }
}
