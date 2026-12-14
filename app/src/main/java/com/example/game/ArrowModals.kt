package com.example.game

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

@Composable
fun LevelSelectorDialog(
  uiState: ArrowGameUiState,
  palette: ArrowPalette,
  onSelectCampaign: (ArrowLevel, Int) -> Unit,
  onSelectProcedural: (Int, String) -> Unit,
  onSelectCustom: (ArrowLevel) -> Unit,
  onDeleteCustom: (Int) -> Unit,
  onDismiss: () -> Unit,
) {
  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 18.dp)
        .heightIn(max = 620.dp),
      shape = RoundedCornerShape(22.dp),
      color = palette.surfaceElevated,
      border = BorderStroke(1.dp, palette.border),
      shadowElevation = 16.dp,
    ) {
      Column {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 14.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Select Level",
            fontSize = 18.sp,
            fontWeight = FontWeight.ExtraBold,
            color = palette.text,
          )
          IconButton(
            onClick = onDismiss,
            modifier = Modifier.size(40.dp).testTag("close_levels_modal"),
          ) {
            Icon(Icons.Rounded.Close, contentDescription = "Close", tint = palette.text)
          }
        }
        HorizontalDivider(color = palette.border)

        Column(
          modifier = Modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Text(
            text = "CAMPAIGN LEVELS",
            fontSize = 11.5.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.8.sp,
            color = palette.textMuted,
          )

          val rows = ArrowEngine.HANDCRAFTED_LEVELS.chunked(3)
          Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            rows.forEachIndexed { rowIdx, rowItems ->
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(9.dp),
              ) {
                rowItems.forEachIndexed { colIdx, lvl ->
                  val idx = rowIdx * 3 + colIdx
                  val stats = uiState.statsMap[lvl.id]
                  val isCurrent = uiState.currentLevelIndex == idx && uiState.mode == GameMode.PLAY
                  val isSolved = stats?.solved == true
                  val borderColor = when {
                    isCurrent -> palette.accent
                    isSolved -> palette.success
                    else -> palette.border
                  }
                  val bgColor = if (isCurrent) palette.accentSoft else palette.surfaceSubtle

                  Surface(
                    modifier = Modifier
                      .weight(1f)
                      .clip(RoundedCornerShape(14.dp))
                      .clickable { onSelectCampaign(lvl, idx) }
                      .testTag("level_tile_${idx + 1}"),
                    shape = RoundedCornerShape(14.dp),
                    color = bgColor,
                    border = BorderStroke(1.5.dp, borderColor),
                  ) {
                    Box(modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp)) {
                      if (isSolved) {
                        Box(
                          modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(palette.success),
                          contentAlignment = Alignment.Center,
                        ) {
                          Icon(
                            Icons.Rounded.Check,
                            contentDescription = "Solved",
                            tint = Color.White,
                            modifier = Modifier.size(11.dp),
                          )
                        }
                      }
                      Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                      ) {
                        Text(
                          text = "${idx + 1}",
                          fontSize = 16.sp,
                          fontWeight = FontWeight.ExtraBold,
                          color = palette.text,
                        )
                        Text(
                          text = "${lvl.size}×${lvl.size} · ${lvl.difficulty}",
                          fontSize = 10.5.sp,
                          fontWeight = FontWeight.SemiBold,
                          color = palette.textMuted,
                          maxLines = 1,
                        )
                        Text(
                          text = if (stats != null) formatElapsedTime(stats.bestMs) else "—",
                          fontSize = 11.sp,
                          fontWeight = FontWeight.Bold,
                          color = palette.accent,
                        )
                      }
                    }
                  }
                }
              }
            }
          }

          Spacer(modifier = Modifier.height(2.dp))
          Text(
            text = "PROCEDURAL GENERATOR (SOLVABLE)",
            fontSize = 11.5.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.8.sp,
            color = palette.textMuted,
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            listOf(6 to "Easy", 8 to "Medium", 10 to "Hard").forEach { (sz, label) ->
              OutlinedButton(
                onClick = { onSelectProcedural(sz, label) },
                modifier = Modifier.weight(1f).height(44.dp).testTag("proc_${sz}_btn"),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, palette.border),
                colors = ButtonDefaults.outlinedButtonColors(
                  containerColor = palette.surface,
                  contentColor = palette.text,
                ),
                contentPadding = PaddingValues(horizontal = 4.dp),
              ) {
                Text(
                  text = "${sz}×${sz} $label",
                  fontSize = 11.5.sp,
                  fontWeight = FontWeight.Bold,
                  maxLines = 1,
                )
              }
            }
          }

          if (uiState.savedCustomLevels.isNotEmpty()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
              text = "SAVED CUSTOM LEVELS",
              fontSize = 11.5.sp,
              fontWeight = FontWeight.ExtraBold,
              letterSpacing = 0.8.sp,
              color = palette.textMuted,
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              uiState.savedCustomLevels.forEachIndexed { idx, cLvl ->
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = palette.surfaceSubtle,
                  border = BorderStroke(1.dp, palette.border),
                ) {
                  Row(
                    modifier = Modifier
                      .fillMaxWidth()
                      .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = cLvl.name,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                      Text(
                        text = "${cLvl.size}×${cLvl.size} · ${cLvl.arrows.size} arrows",
                        fontSize = 11.5.sp,
                        color = palette.textMuted,
                      )
                    }
                    Button(
                      onClick = { onSelectCustom(cLvl) },
                      modifier = Modifier.height(36.dp),
                      shape = RoundedCornerShape(10.dp),
                      colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                      contentPadding = PaddingValues(horizontal = 14.dp),
                    ) {
                      Text("Play", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    IconButton(
                      onClick = { onDeleteCustom(idx) },
                      modifier = Modifier.size(36.dp),
                    ) {
                      Icon(
                        Icons.Rounded.Delete,
                        contentDescription = "Delete Custom Level",
                        tint = palette.danger,
                        modifier = Modifier.size(18.dp),
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
fun VictoryDialog(
  victory: VictoryState,
  palette: ArrowPalette,
  onReplay: () -> Unit,
  onSaveCustom: () -> Unit,
  onNext: () -> Unit,
) {
  Dialog(
    onDismissRequest = onReplay,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp),
      shape = RoundedCornerShape(22.dp),
      color = palette.surfaceElevated,
      border = BorderStroke(1.dp, palette.border),
      shadowElevation = 18.dp,
    ) {
      Column {
        Column(
          modifier = Modifier.padding(20.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Box(
            modifier = Modifier
              .size(58.dp)
              .clip(RoundedCornerShape(18.dp))
              .background(palette.accentSoft),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              Icons.Rounded.Check,
              contentDescription = "Level Cleared",
              tint = palette.accent,
              modifier = Modifier.size(32.dp),
            )
          }
          Spacer(modifier = Modifier.height(10.dp))
          Text(
            text = "${victory.level.name} Cleared!",
            fontSize = 18.sp,
            fontWeight = FontWeight.ExtraBold,
            color = palette.text,
            textAlign = TextAlign.Center,
          )
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = if (victory.isTestingCustom) {
              "Custom level verified & completed!"
            } else {
              "${victory.level.size}×${victory.level.size} · ${victory.level.difficulty}"
            },
            fontSize = 13.sp,
            color = palette.textMuted,
          )

          if (victory.isNewBest) {
            Spacer(modifier = Modifier.height(8.dp))
            Box(
              modifier = Modifier
                .clip(CircleShape)
                .background(palette.successSoft)
                .padding(horizontal = 12.dp, vertical = 4.dp),
            ) {
              Text(
                text = "NEW BEST TIME",
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                color = palette.success,
              )
            }
          }

          Spacer(modifier = Modifier.height(16.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            VictoryStatBox("Time", formatElapsedTime(victory.elapsedMs), palette, Modifier.weight(1f))
            VictoryStatBox("Moves", victory.moves.toString(), palette, Modifier.weight(1f))
            VictoryStatBox("Best", formatElapsedTime(victory.bestMs), palette, Modifier.weight(1f))
          }
        }

        HorizontalDivider(color = palette.border)
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(14.dp),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          OutlinedButton(
            onClick = onReplay,
            modifier = Modifier.height(44.dp).testTag("victory_replay_btn"),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, palette.border),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.text),
          ) {
            Text("Replay", fontWeight = FontWeight.Bold)
          }
          if (victory.isTestingCustom) {
            OutlinedButton(
              onClick = onSaveCustom,
              modifier = Modifier.height(44.dp).testTag("victory_save_btn"),
              shape = RoundedCornerShape(12.dp),
              border = BorderStroke(1.dp, palette.border),
              colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.text),
            ) {
              Text("Save", fontWeight = FontWeight.Bold)
            }
          }
          Button(
            onClick = onNext,
            modifier = Modifier.weight(1f).height(44.dp).testTag("victory_next_btn"),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
          ) {
            val label = when {
              victory.isTestingCustom -> "Back to Editor"
              victory.hasNextCampaign -> "Next Level"
              else -> "New Endless Puzzle"
            }
            Text(label, fontWeight = FontWeight.Bold, maxLines = 1)
          }
        }
      }
    }
  }
}

@Composable
private fun VictoryStatBox(
  label: String,
  value: String,
  palette: ArrowPalette,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(12.dp),
    color = palette.surfaceSubtle,
    border = BorderStroke(1.dp, palette.border),
  ) {
    Column(
      modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(value, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = palette.text)
      Text(label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = palette.textMuted)
    }
  }
}

@Composable
fun JsonExportImportDialog(
  uiState: ArrowGameUiState,
  palette: ArrowPalette,
  onNameChange: (String) -> Unit,
  onSaveToList: (String) -> Unit,
  onImportJson: (String) -> String?,
  onToast: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  var nameText by remember(uiState.showJsonModal) { mutableStateOf(uiState.editorName) }
  var jsonText by remember(uiState.showJsonModal) {
    mutableStateOf(
      ArrowEngine.levelToJson(
        ArrowLevel(
          id = "custom_${System.currentTimeMillis()}",
          name = uiState.editorName.trim().ifEmpty { "Custom Puzzle" },
          difficulty = "Custom",
          size = uiState.editorSize,
          arrows = uiState.editorArrows,
        )
      )
    )
  }
  var errorText by remember { mutableStateOf<String?>(null) }

  val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
    if (uri != null) {
      runCatching {
        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
      }.onSuccess { content ->
        if (!content.isNullOrBlank()) {
          jsonText = content
          errorText = onImportJson(content)
        }
      }.onFailure {
        errorText = "Unable to read selected file."
      }
    }
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 18.dp)
        .heightIn(max = 620.dp),
      shape = RoundedCornerShape(22.dp),
      color = palette.surfaceElevated,
      border = BorderStroke(1.dp, palette.border),
      shadowElevation = 18.dp,
    ) {
      Column {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 14.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text("Export / Import JSON", fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = palette.text)
          IconButton(onClick = onDismiss, modifier = Modifier.size(40.dp)) {
            Icon(Icons.Rounded.Close, contentDescription = "Close", tint = palette.text)
          }
        }
        HorizontalDivider(color = palette.border)

        Column(
          modifier = Modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text("LEVEL NAME", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = palette.textMuted)
          OutlinedTextField(
            value = nameText,
            onValueChange = {
              nameText = it.take(32)
              onNameChange(nameText)
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
            colors = OutlinedTextFieldDefaults.colors(
              focusedBorderColor = palette.accent,
              unfocusedBorderColor = palette.border,
              focusedTextColor = palette.text,
              unfocusedTextColor = palette.text,
            ),
          )

          Text("LEVEL JSON", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = palette.textMuted)
          OutlinedTextField(
            value = jsonText,
            onValueChange = {
              jsonText = it
              errorText = null
            },
            modifier = Modifier
              .fillMaxWidth()
              .height(160.dp),
            shape = RoundedCornerShape(12.dp),
            textStyle = androidx.compose.ui.text.TextStyle(
              fontFamily = FontFamily.Monospace,
              fontSize = 12.sp,
            ),
            colors = OutlinedTextFieldDefaults.colors(
              focusedBorderColor = palette.accent,
              unfocusedBorderColor = palette.border,
              focusedTextColor = palette.text,
              unfocusedTextColor = palette.text,
            ),
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            OutlinedButton(
              onClick = {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("Arrow Escape JSON", jsonText))
                onToast("JSON copied!")
              },
              modifier = Modifier.weight(1f).height(40.dp),
              shape = RoundedCornerShape(10.dp),
              border = BorderStroke(1.dp, palette.border),
              contentPadding = PaddingValues(horizontal = 6.dp),
            ) {
              Text("Copy", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = palette.text)
            }
            OutlinedButton(
              onClick = {
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                  type = "application/json"
                  putExtra(Intent.EXTRA_SUBJECT, "Arrow Escape: $nameText")
                  putExtra(Intent.EXTRA_TEXT, jsonText)
                }
                context.startActivity(Intent.createChooser(sendIntent, "Export Level JSON"))
              },
              modifier = Modifier.weight(1f).height(40.dp),
              shape = RoundedCornerShape(10.dp),
              border = BorderStroke(1.dp, palette.border),
              contentPadding = PaddingValues(horizontal = 6.dp),
            ) {
              Text("Share", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = palette.text)
            }
            OutlinedButton(
              onClick = { filePicker.launch(arrayOf("application/json", "text/plain", "*/*")) },
              modifier = Modifier.weight(1f).height(40.dp),
              shape = RoundedCornerShape(10.dp),
              border = BorderStroke(1.dp, palette.border),
              contentPadding = PaddingValues(horizontal = 6.dp),
            ) {
              Text("Load File", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = palette.text)
            }
          }

          if (errorText != null) {
            Text(
              text = errorText!!,
              fontSize = 12.sp,
              fontWeight = FontWeight.SemiBold,
              color = palette.danger,
            )
          }
        }

        HorizontalDivider(color = palette.border)
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(14.dp),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          OutlinedButton(
            onClick = { onSaveToList(nameText) },
            modifier = Modifier.weight(1f).height(42.dp),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, palette.border),
          ) {
            Text("Save to List", fontWeight = FontWeight.Bold, color = palette.text)
          }
          Button(
            onClick = { errorText = onImportJson(jsonText) },
            modifier = Modifier.weight(1f).height(42.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
          ) {
            Text("Import JSON", fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }
}
