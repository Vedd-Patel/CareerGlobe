package com.careerglobe.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.careerglobe.app.data.MatchCard
import com.careerglobe.app.theme.Cg
import com.careerglobe.app.theme.Radius
import com.careerglobe.app.util.ago
import com.careerglobe.app.util.employmentLabel
import com.careerglobe.app.util.salary
import com.careerglobe.app.util.workMode
import com.careerglobe.app.util.yearsLabel

/** Everything a job card shows. */
data class JobCardData(
    val jobId: Long, val title: String, val companyName: String = "", val logoUrl: String? = null, val cities: List<String> = emptyList(),
    val workMode: String? = null, val firstSeen: String? = null, val score: Int? = null, val reason: String? = null,
    val isNew: Boolean = false, val saved: Boolean = false, val closed: Boolean = false,
    val employmentType: String? = null, val yearsMin: Int? = null, val yearsMax: Int? = null, val salaryMin: Long? = null, val salaryMax: Long? = null
)

fun MatchCard.toCard() = JobCardData(jobId, title, companyName, logoUrl, cities, workMode, firstSeen, score, reasons?.summary, new, saved, false, employmentType, yearsMin, yearsMax, salaryMin, salaryMax)

/** Ranked job card: score ring, title, company line, tags for type, experience and pay, the one-line reason. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun JobCard(job: JobCardData, onOpen: () -> Unit, onSave: (() -> Unit)? = null, modifier: Modifier = Modifier) {
    val c = Cg.colors
    val where = (job.cities.take(2) + workMode(job.workMode)).filter { it.isNotEmpty() }.joinToString(" · ").ifEmpty { "India" }
    val tags = listOf(employmentLabel(job.employmentType), yearsLabel(job.yearsMin, job.yearsMax), salary(job.salaryMin, job.salaryMax)).filter { it.isNotEmpty() }
    CgCard(modifier.alpha(if (job.closed) 0.7f else 1f), onClick = onOpen) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
            if (job.score != null) ScoreRing(job.score, 44.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(job.title, style = Cg.type.heading.copy(fontSize = 16.sp, lineHeight = 21.sp), color = c.text, modifier = Modifier.weight(1f, fill = false), maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (job.isNew) Text("NEW", style = Cg.type.caption.copy(fontSize = 10.sp), color = c.onAccent, modifier = Modifier.clip(RoundedCornerShape(Radius.xs)).background(c.accent).padding(horizontal = 6.dp, vertical = 2.dp))
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (job.companyName.isNotEmpty()) Logo(job.logoUrl, job.companyName, 20.dp)
                    Text(listOf(job.companyName, where, ago(job.firstSeen)).filter { it.isNotEmpty() }.joinToString(" · "), style = Cg.type.caption, color = c.text2, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (tags.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    tags.forEach { t -> Text(t, style = Cg.type.caption.copy(fontSize = 11.sp), color = c.text2, modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(c.raised).border(1.dp, c.line.copy(alpha = 0.7f), RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 2.dp)) }
                }
                job.reason?.takeIf { it.isNotEmpty() }?.let { Text(it, style = Cg.type.caption, color = c.text3) }
            }
            if (onSave != null) Box(
                Modifier.size(40.dp).clip(CircleShape).background(if (job.saved) c.accentSoft else c.surface).border(1.dp, if (job.saved) Color_Transparent else c.line, CircleShape).clickable(onClick = onSave),
                contentAlignment = Alignment.Center
            ) { Icon(if (job.saved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder, if (job.saved) "Saved" else "Save job", tint = if (job.saved) c.accent else c.text2) }
        }
    }
}

private val Color_Transparent = androidx.compose.ui.graphics.Color.Transparent
