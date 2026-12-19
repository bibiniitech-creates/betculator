package com.bibiniitech.betculator.ui.components

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bibiniitech.betculator.engine.CalibrationBucket
import com.bibiniitech.betculator.engine.SlipRiskTier
import com.bibiniitech.betculator.engine.SlipSummary
import com.bibiniitech.betculator.engine.VolatilityAssessment
import com.bibiniitech.betculator.engine.VolatilityLevel
import com.bibiniitech.betculator.ui.theme.PitchAmber
import com.bibiniitech.betculator.ui.theme.PitchCoral
import java.util.Locale

fun Double.pct1(): String = String.format(Locale.US, "%.1f%%", this * 100.0)
fun Double.pct0(): String = String.format(Locale.US, "%.0f%%", this * 100.0)
fun Double.num2(): String = String.format(Locale.US, "%.2f", this)
fun Double.signedPct1(): String = String.format(Locale.US, "%+.1f%%", this)
fun Double.signedNum2(): String = String.format(Locale.US, "%+.2f", this)

fun sharePlainText(context: Context, chooserTitle: String, body: String) {
  val intent = Intent(Intent.ACTION_SEND).apply {
    type = "text/plain"
    putExtra(Intent.EXTRA_TEXT, body)
  }
  context.startActivity(Intent.createChooser(intent, chooserTitle))
}

@Composable
fun TeamCrestBadge(
  shortName: String,
  colorHex: Long,
  size: Dp = 36.dp,
) {
  val accent = Color(colorHex)
  Box(
    modifier = Modifier
      .size(size)
      .clip(CircleShape)
      .background(accent.copy(alpha = 0.16f))
      .border(1.5.dp, accent.copy(alpha = 0.85f), CircleShape),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = shortName.take(3),
      style = MaterialTheme.typography.labelSmall.copy(
        fontWeight = FontWeight.ExtraBold,
        fontSize = if (size >= 40.dp) 12.sp else 10.sp,
      ),
      color = MaterialTheme.colorScheme.onSurface,
      maxLines = 1,
    )
  }
}

@Composable
fun ThreeWayProbabilityBar(
  homeLabel: String,
  awayLabel: String,
  probHome: Double,
  probDraw: Double,
  probAway: Double,
  modifier: Modifier = Modifier,
) {
  val primary = MaterialTheme.colorScheme.primary
  val secondary = MaterialTheme.colorScheme.secondary
  val neutral = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.40f)
  val wHome = probHome.toFloat().coerceAtLeast(0.06f)
  val wDraw = probDraw.toFloat().coerceAtLeast(0.06f)
  val wAway = probAway.toFloat().coerceAtLeast(0.06f)

  Column(modifier = modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "$homeLabel ${probHome.pct0()}",
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
        color = primary,
        maxLines = 1,
      )
      Text(
        text = "Draw ${probDraw.pct0()}",
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
      )
      Text(
        text = "$awayLabel ${probAway.pct0()}",
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
        color = secondary,
        maxLines = 1,
      )
    }
    Spacer(modifier = Modifier.height(6.dp))
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .height(7.dp)
        .clip(RoundedCornerShape(999.dp)),
      horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      Box(modifier = Modifier.weight(wHome).height(7.dp).background(primary))
      Box(modifier = Modifier.weight(wDraw).height(7.dp).background(neutral))
      Box(modifier = Modifier.weight(wAway).height(7.dp).background(secondary))
    }
  }
}

@Composable
fun VolatilityChip(volatility: VolatilityAssessment) {
  val primary = MaterialTheme.colorScheme.primary
  val (tint, volTag) = when (volatility.level) {
    VolatilityLevel.LOW -> primary to "Low Vol"
    VolatilityLevel.MODERATE -> PitchAmber to "Med Vol"
    VolatilityLevel.HIGH -> PitchCoral to "High Vol"
  }
  Surface(
    shape = RoundedCornerShape(999.dp),
    color = tint.copy(alpha = 0.14f),
    border = BorderStroke(1.dp, tint.copy(alpha = 0.42f)),
  ) {
    Text(
      text = "${volatility.confidenceScore}% • $volTag",
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
      color = tint,
      maxLines = 1,
    )
  }
}

@Composable
fun ValueEdgePill(edgePct: Double) {
  val primary = MaterialTheme.colorScheme.primary
  val tint = when {
    edgePct >= 3.0 -> primary
    edgePct <= -3.0 -> PitchCoral
    else -> MaterialTheme.colorScheme.onSurfaceVariant
  }
  Surface(
    shape = RoundedCornerShape(999.dp),
    color = tint.copy(alpha = 0.14f),
    border = BorderStroke(1.dp, tint.copy(alpha = 0.45f)),
  ) {
    Text(
      text = "${edgePct.signedPct1()} Edge",
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
      color = tint,
      maxLines = 1,
    )
  }
}

@Composable
fun CleanSegmentedControl(
  options: List<String>,
  selectedIndex: Int,
  onSelect: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(12.dp),
    color = MaterialTheme.colorScheme.surfaceVariant,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
  ) {
    Row(
      modifier = Modifier.padding(4.dp),
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      options.forEachIndexed { index, label ->
        val selected = index == selectedIndex
        Surface(
          modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(9.dp))
            .clickable { onSelect(index) },
          shape = RoundedCornerShape(9.dp),
          color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        ) {
          Text(
            text = label,
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.labelMedium.copy(
              fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            ),
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}

@Composable
fun SectionHeader(
  title: String,
  subtitle: String? = null,
) {
  Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
    Text(
      text = title,
      style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
      color = MaterialTheme.colorScheme.onBackground,
    )
    if (subtitle != null) {
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

/**
 * Interactive 5x5 Dixon-Coles Scoreline Probability Heatmap (Home 0..4 vs Away 0..4).
 */
@Composable
fun ScorelineMatrixHeatmap(
  homeShort: String,
  awayShort: String,
  matrix: List<List<Double>>,
) {
  val primary = MaterialTheme.colorScheme.primary
  val secondary = MaterialTheme.colorScheme.secondary
  val displayMax = minOf(4, matrix.size - 1)
  val maxCellProb = (0..displayMax).maxOf { h ->
    (0..displayMax).maxOf { a -> matrix[h][a] }
  }.coerceAtLeast(0.01)

  Column(
    modifier = Modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(5.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "$homeShort \\ $awayShort",
        modifier = Modifier.width(56.dp),
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      for (a in 0..displayMax) {
        Text(
          text = "$a",
          modifier = Modifier.weight(1f),
          textAlign = TextAlign.Center,
          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
          color = secondary,
        )
      }
    }

    for (h in 0..displayMax) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
      ) {
        Text(
          text = "$h",
          modifier = Modifier.width(51.dp),
          textAlign = TextAlign.Center,
          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
          color = primary,
        )
        for (a in 0..displayMax) {
          val p = matrix[h][a]
          val intensity = (p / maxCellProb).toFloat().coerceIn(0f, 1f)
          val cellColor = when {
            h > a -> primary.copy(alpha = 0.08f + intensity * 0.58f)
            h == a -> PitchAmber.copy(alpha = 0.08f + intensity * 0.52f)
            else -> secondary.copy(alpha = 0.08f + intensity * 0.58f)
          }
          val isTopCell = p >= maxCellProb * 0.999
          Box(
            modifier = Modifier
              .weight(1f)
              .height(38.dp)
              .clip(RoundedCornerShape(8.dp))
              .background(cellColor)
              .border(
                width = if (isTopCell) 1.5.dp else 0.5.dp,
                color = if (isTopCell) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                shape = RoundedCornerShape(8.dp),
              ),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = String.format(Locale.US, "%.1f%%", p * 100.0),
              style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (isTopCell) FontWeight.ExtraBold else FontWeight.Medium,
                fontSize = 10.sp,
              ),
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
            )
          }
        }
      }
    }
  }
}

@Composable
fun CalibrationCurveChart(
  buckets: List<CalibrationBucket>,
  modifier: Modifier = Modifier,
) {
  val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
  val diagColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
  val lineColor = MaterialTheme.colorScheme.primary
  val pointColor = MaterialTheme.colorScheme.secondary

  Column(modifier = modifier.fillMaxWidth()) {
    Canvas(
      modifier = Modifier
        .fillMaxWidth()
        .height(164.dp)
        .padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
      val w = size.width
      val h = size.height

      listOf(0.25f, 0.50f, 0.75f).forEach { frac ->
        drawLine(gridColor, Offset(0f, h * (1f - frac)), Offset(w, h * (1f - frac)), strokeWidth = 1f)
        drawLine(gridColor, Offset(w * frac, 0f), Offset(w * frac, h), strokeWidth = 1f)
      }

      drawLine(
        color = diagColor,
        start = Offset(0f, h),
        end = Offset(w, 0f),
        strokeWidth = 2.5f,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
      )

      val populated = buckets.filter { it.count > 0 }
      val points = populated.map { b ->
        Offset(
          x = (b.avgPredictedProb.toFloat().coerceIn(0f, 1f)) * w,
          y = (1f - b.observedHitRate.toFloat().coerceIn(0f, 1f)) * h,
        )
      }

      for (i in 0 until points.size - 1) {
        drawLine(lineColor, points[i], points[i + 1], strokeWidth = 4f, cap = StrokeCap.Round)
      }

      points.forEach { pt ->
        drawCircle(color = lineColor, radius = 9f, center = pt)
        drawCircle(color = pointColor, radius = 4.5f, center = pt)
      }
    }

    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 8.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text("0% Pred", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      Text("Dashed = Ideal Calibration", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      Text("100% Pred", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
  }
}

@Composable
fun MetricInfoButton(
  title: String,
  explanation: String,
) {
  var showDialog by remember { mutableStateOf(false) }

  if (showDialog) {
    AlertDialog(
      onDismissRequest = { showDialog = false },
      title = { Text(title, fontWeight = FontWeight.Bold) },
      text = {
        Text(
          text = explanation,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      },
      confirmButton = {
        TextButton(onClick = { showDialog = false }) { Text("Got it") }
      },
    )
  }

  IconButton(
    onClick = { showDialog = true },
    modifier = Modifier.size(22.dp),
  ) {
    Icon(
      imageVector = Icons.AutoMirrored.Filled.HelpOutline,
      contentDescription = "Explain $title",
      tint = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.size(15.dp),
    )
  }
}

@Composable
fun UnitProfitLossSparkline(
  series: List<Double>,
  modifier: Modifier = Modifier,
) {
  if (series.size < 2) return
  val primary = MaterialTheme.colorScheme.primary
  val zeroColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
  val isPositive = (series.lastOrNull() ?: 0.0) >= 0.0
  val lineColor = if (isPositive) primary else PitchCoral

  val minVal = minOf(series.minOrNull() ?: 0.0, 0.0)
  val maxVal = maxOf(series.maxOrNull() ?: 0.0, 0.0)
  val range = (maxVal - minVal).coerceAtLeast(0.5)

  Column(modifier = modifier.fillMaxWidth()) {
    Canvas(
      modifier = Modifier
        .fillMaxWidth()
        .height(92.dp)
        .padding(horizontal = 6.dp, vertical = 6.dp),
    ) {
      val w = size.width
      val h = size.height
      val zeroY = ((maxVal - 0.0) / range).toFloat() * h
      drawLine(
        color = zeroColor,
        start = Offset(0f, zeroY),
        end = Offset(w, zeroY),
        strokeWidth = 1.5f,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f)),
      )
      val stepX = w / (series.size - 1).coerceAtLeast(1)
      val pts = series.mapIndexed { idx, v ->
        Offset(
          x = idx * stepX,
          y = ((maxVal - v) / range).toFloat().coerceIn(0f, 1f) * h,
        )
      }
      for (i in 0 until pts.size - 1) {
        drawLine(lineColor, pts[i], pts[i + 1], strokeWidth = 3.5f, cap = StrokeCap.Round)
      }
      pts.lastOrNull()?.let { endPt ->
        drawCircle(color = lineColor, radius = 6.5f, center = endPt)
      }
    }
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 6.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text("Start (0.0u)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      Text(
        text = "Cumulative Flat-Stake: ${(series.lastOrNull() ?: 0.0).signedNum2()}u",
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
        color = lineColor,
      )
    }
  }
}

@Composable
fun SlipLabDialog(
  summary: SlipSummary,
  onRemoveLeg: (String) -> Unit,
  onLogSlip: () -> Unit,
  onShareSlip: () -> Unit,
  onClearAll: () -> Unit,
  onDismiss: () -> Unit,
) {
  var stakeText by remember(summary.quarterKellyStake) {
    val suggested = if (summary.quarterKellyStake >= 1.0) summary.quarterKellyStake.toInt().toString() else "20"
    mutableStateOf(suggested)
  }
  val stake = stakeText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
  val primary = MaterialTheme.colorScheme.primary
  val riskColor = when (summary.riskTier) {
    SlipRiskTier.STEADY -> primary
    SlipRiskTier.BALANCED -> PitchAmber
    SlipRiskTier.LONGSHOT -> PitchCoral
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text("Slip Lab (${summary.legs.size} Legs)", fontWeight = FontWeight.Bold)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          Surface(
            shape = RoundedCornerShape(999.dp),
            color = riskColor.copy(alpha = 0.16f),
          ) {
            Text(
              text = summary.riskTier.label,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
              color = riskColor,
            )
          }
          if (summary.legs.isNotEmpty()) {
            IconButton(onClick = onShareSlip, modifier = Modifier.size(28.dp)) {
              Icon(Icons.Default.Share, contentDescription = "Share Slip", tint = primary, modifier = Modifier.size(17.dp))
            }
          }
        }
      }
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.surfaceVariant,
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column {
                Text("Combined Model Prob", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                  text = summary.combinedModelProb.pct1(),
                  style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                  color = primary,
                )
              }
              Column(horizontalAlignment = Alignment.End) {
                Text("Fair / Bookie Odds", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                  text = "@${summary.combinedFairOdds.num2()}${summary.combinedBookmakerOdds?.let { " / @${it.num2()}" } ?: ""}",
                  style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                )
              }
            }
            summary.combinedEvPct?.let { ev ->
              Text(
                text = "Expected Value (EV): ${ev.signedPct1()}",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = if (ev >= 0.0) primary else PitchCoral,
              )
            }
            if (summary.quarterKellyPct > 0.0) {
              Text(
                text = "Fractional Kelly (Bankroll ${summary.bankroll.toInt()}): ¼K ${summary.quarterKellyStake.num2()} (${String.format(Locale.US, "%.1f%%", summary.quarterKellyPct)}) • ½K ${summary.halfKellyStake.num2()}",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = primary,
              )
            }
            Text(
              text = summary.guidance,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        // Educational Stake Return Simulator
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          OutlinedTextField(
            value = stakeText,
            onValueChange = { s -> if (s.length <= 7 && s.all { it.isDigit() || it == '.' }) stakeText = s },
            label = { Text("Sim Stake") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.width(105.dp),
            shape = RoundedCornerShape(10.dp),
          )
          val oddsToUse = summary.combinedBookmakerOdds ?: summary.combinedFairOdds
          val potentialReturn = stake * oddsToUse
          val expectedValueReturn = stake * summary.combinedModelProb * oddsToUse
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "If All Hit: ${String.format(Locale.US, "%.2f", potentialReturn)}",
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            )
            Text(
              text = "Avg Expected Return: ${String.format(Locale.US, "%.2f", expectedValueReturn)}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        if (summary.legs.isNotEmpty()) {
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
              onClick = onLogSlip,
              modifier = Modifier
                .weight(1f)
                .height(38.dp),
              shape = RoundedCornerShape(10.dp),
            ) {
              Icon(Icons.Default.BookmarkAdded, contentDescription = null, modifier = Modifier.size(15.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Log Slip", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
            }
            OutlinedButton(
              onClick = onShareSlip,
              modifier = Modifier
                .weight(1f)
                .height(38.dp),
              shape = RoundedCornerShape(10.dp),
            ) {
              Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(15.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Share", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
            }
          }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        LazyColumn(
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 180.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          items(summary.legs, key = { it.id }) { leg ->
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Text(
                    text = leg.leagueName,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = leg.matchLabel,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = "${leg.selection} • Model ${leg.modelProbability.pct1()}${leg.decimalOdds?.let { " • @${it.num2()}" } ?: ""}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                IconButton(onClick = { onRemoveLeg(leg.id) }, modifier = Modifier.size(28.dp)) {
                  Icon(Icons.Default.Close, contentDescription = "Remove leg", modifier = Modifier.size(16.dp))
                }
              }
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) { Text("Done") }
    },
    dismissButton = {
      if (summary.legs.isNotEmpty()) {
        TextButton(onClick = {
          onClearAll()
          onDismiss()
        }) {
          Text("Clear Slip", color = PitchCoral)
        }
      }
    },
  )
}
