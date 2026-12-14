package com.example

import android.app.Activity
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.game.ArrowBoardCanvas
import com.example.game.ArrowGameViewModel
import com.example.game.ArrowPalette
import com.example.game.DarkArrowPalette
import com.example.game.GameMode
import com.example.game.JsonExportImportDialog
import com.example.game.LevelSelectorDialog
import com.example.game.LightArrowPalette
import com.example.game.ValidationState
import com.example.game.VictoryDialog
import com.example.game.formatElapsedTime
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      ArrowEscapeScreen(onExitApp = { finish() })
    }
  }
}

@Composable
fun ArrowEscapeScreen(
  onExitApp: () -> Unit,
  vm: ArrowGameViewModel = viewModel(),
) {
  val uiState by vm.uiState.collectAsStateWithLifecycle()
  val systemDark = isSystemInDarkTheme()

  LaunchedEffect(Unit) {
    vm.initDefaultThemeIfUnset(systemDark)
  }

  val palette = if (uiState.isDarkTheme) DarkArrowPalette else LightArrowPalette
  val view = LocalView.current

  if (!view.isInEditMode) {
    SideEffect {
      val window = (view.context as? Activity)?.window ?: return@SideEffect
      val controller = WindowCompat.getInsetsController(window, view)
      controller.isAppearanceLightStatusBars = !uiState.isDarkTheme
      controller.isAppearanceLightNavigationBars = !uiState.isDarkTheme
    }
  }

  val lifecycleOwner = LocalLifecycleOwner.current
  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_PAUSE -> vm.onAppPaused()
        Lifecycle.Event.ON_RESUME -> vm.onAppResumed()
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  BackHandler {
    if (!vm.handleBackPressed()) {
      onExitApp()
    }
  }

  MyApplicationTheme(darkTheme = uiState.isDarkTheme, dynamicColor = false) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(Brush.verticalGradient(listOf(palette.bgAccent, palette.bg)))
        .windowInsetsPadding(WindowInsets.safeDrawing)
        .testTag("arrow_escape_root"),
      contentAlignment = Alignment.Center,
    ) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .widthIn(max = 480.dp)
          .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        // 1. Top Header Bar
        TopBar(
          uiState = uiState,
          palette = palette,
          onOpenLevels = vm::openLevelSelector,
          onToggleMute = vm::toggleMute,
          onToggleTheme = vm::toggleTheme,
          onToggleEditor = vm::toggleEditorMode,
        )

        // 2. Progress Strip (Play) or Editor Controls Bar (Editor)
        if (uiState.mode == GameMode.PLAY) {
          PlayStatusStrip(uiState = uiState, palette = palette)
        } else {
          EditorControlsBar(
            uiState = uiState,
            palette = palette,
            onMinusSize = { vm.adjustEditorSize(-1) },
            onPlusSize = { vm.adjustEditorSize(1) },
            onOpenJson = vm::openJsonModal,
            onClear = vm::clearEditorBoard,
          )
        }

        // 3. Centered High-DPI Square Board Stage
        BoxWithConstraints(
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth(),
          contentAlignment = Alignment.Center,
        ) {
          val side = minOf(maxWidth, maxHeight)
          Surface(
            modifier = Modifier
              .size(side)
              .aspectRatio(1f),
            shape = RoundedCornerShape(22.dp),
            color = palette.surface,
            border = BorderStroke(1.dp, palette.border),
            shadowElevation = 8.dp,
          ) {
            Box(modifier = Modifier.fillMaxSize()) {
              ArrowBoardCanvas(
                uiState = uiState,
                palette = palette,
                onPullArrow = vm::attemptPullArrow,
                onPruneAnimations = vm::pruneFinishedAnimations,
                onEditorAddArrow = vm::addEditorArrow,
                onEditorDeleteArrow = vm::deleteEditorArrow,
                onEditorDrawTick = vm::playDrawStepTick,
                modifier = Modifier.fillMaxSize(),
              )

              // Floating Toast inside Board
              androidx.compose.animation.AnimatedVisibility(
                visible = uiState.toastMessage != null,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(180)),
                modifier = Modifier
                  .align(Alignment.BottomCenter)
                  .padding(bottom = 14.dp),
              ) {
                Surface(
                  shape = CircleShape,
                  color = palette.text,
                  shadowElevation = 4.dp,
                ) {
                  Text(
                    text = uiState.toastMessage.orEmpty(),
                    color = palette.surface,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                  )
                }
              }
            }
          }
        }

        // 4. Bottom Action Toolbar
        if (uiState.mode == GameMode.PLAY) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            BottomActionButton(
              icon = Icons.Rounded.GridView,
              label = "Levels",
              palette = palette,
              onClick = vm::openLevelSelector,
              modifier = Modifier.weight(1f).testTag("levels_button"),
            )
            BottomActionButton(
              icon = Icons.AutoMirrored.Rounded.Undo,
              label = "Undo",
              palette = palette,
              enabled = uiState.canUndo,
              onClick = vm::undoMove,
              modifier = Modifier.weight(1f).testTag("undo_button"),
            )
            BottomActionButton(
              icon = Icons.Rounded.Lightbulb,
              label = "Hint",
              palette = palette,
              accentOutline = true,
              onClick = vm::triggerHint,
              modifier = Modifier.weight(1f).testTag("hint_button"),
            )
            BottomActionButton(
              icon = Icons.Rounded.Refresh,
              label = "Restart",
              palette = palette,
              onClick = vm::restartCurrentLevel,
              modifier = Modifier.weight(1f).testTag("restart_button"),
            )
          }
        } else {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            BottomActionButton(
              icon = Icons.AutoMirrored.Rounded.Undo,
              label = "Undo",
              palette = palette,
              enabled = uiState.editorArrows.isNotEmpty(),
              onClick = vm::undoEditorArrow,
              modifier = Modifier.weight(1f).testTag("editor_undo_button"),
            )
            BottomActionButton(
              icon = Icons.Rounded.CheckCircle,
              label = "Validate",
              palette = palette,
              accentOutline = true,
              onClick = { vm.validateEditorBoard(silent = false) },
              modifier = Modifier.weight(1f).testTag("editor_validate_button"),
            )
            BottomActionButton(
              icon = Icons.Rounded.PlayArrow,
              label = "Play",
              palette = palette,
              primary = true,
              onClick = vm::playCustomEditorLevel,
              modifier = Modifier.weight(1f).testTag("editor_play_button"),
            )
            BottomActionButton(
              icon = Icons.Rounded.Close,
              label = "Exit",
              palette = palette,
              onClick = vm::exitEditorMode,
              modifier = Modifier.weight(1f).testTag("editor_exit_button"),
            )
          }
        }

        // 5. Clickable Developer Credit Footer
        val uriHandler = LocalUriHandler.current
        Box(
          modifier = Modifier
            .align(Alignment.CenterHorizontally)
            .clip(RoundedCornerShape(8.dp))
            .clickable {
              runCatching { uriHandler.openUri("https://fb.com/Takirul.Islam.10") }
            }
            .padding(horizontal = 10.dp, vertical = 4.dp)
            .testTag("developer_credit"),
        ) {
          Text(
            text = buildAnnotatedString {
              append("Developed by ")
              withStyle(
                SpanStyle(
                  color = palette.accent,
                  fontWeight = FontWeight.Bold,
                  textDecoration = TextDecoration.Underline,
                )
              ) {
                append("Takirul Islam")
              }
            },
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = palette.textMuted,
          )
        }
      }

      // Modals
      if (uiState.showLevelSelector) {
        LevelSelectorDialog(
          uiState = uiState,
          palette = palette,
          onSelectCampaign = { lvl, idx -> vm.loadLevel(lvl, idx, false) },
          onSelectProcedural = { sz, label -> vm.startProceduralLevel(sz, label) },
          onSelectCustom = { lvl -> vm.loadLevel(lvl, -1, false) },
          onDeleteCustom = vm::deleteSavedCustomLevel,
          onDismiss = vm::closeAllModals,
        )
      }

      val victory = uiState.victoryState
      if (victory != null) {
        VictoryDialog(
          victory = victory,
          palette = palette,
          onReplay = vm::restartCurrentLevel,
          onSaveCustom = vm::saveVictoryCustomLevel,
          onNext = vm::onVictoryNext,
        )
      }

      if (uiState.showJsonModal) {
        JsonExportImportDialog(
          uiState = uiState,
          palette = palette,
          onNameChange = vm::updateEditorName,
          onSaveToList = { name -> vm.saveEditorToCustomList(name) },
          onImportJson = vm::importEditorJson,
          onToast = vm::showToast,
          onDismiss = vm::closeAllModals,
        )
      }
    }
  }
}

@Composable
private fun TopBar(
  uiState: com.example.game.ArrowGameUiState,
  palette: ArrowPalette,
  onOpenLevels: () -> Unit,
  onToggleMute: () -> Unit,
  onToggleTheme: () -> Unit,
  onToggleEditor: () -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Row(
      modifier = Modifier.weight(1f),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      val titleText = if (uiState.mode == GameMode.PLAY) {
        val prefix = when {
          uiState.currentLevelIndex >= 0 -> "Lv ${uiState.currentLevelIndex + 1}"
          uiState.isTestingCustom -> "Custom"
          else -> "Endless"
        }
        "$prefix · ${uiState.activeLevel.name}"
      } else {
        "Editor · ${uiState.editorSize}×${uiState.editorSize}"
      }

      Surface(
        modifier = Modifier
          .weight(1f, fill = false)
          .height(40.dp)
          .clip(CircleShape)
          .clickable(onClick = onOpenLevels)
          .testTag("level_pill_button"),
        shape = CircleShape,
        color = palette.surface,
        border = BorderStroke(1.dp, palette.border),
        shadowElevation = 2.dp,
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
          Box(
            modifier = Modifier
              .size(8.dp)
              .clip(CircleShape)
              .background(palette.accent),
          )
          Text(
            text = titleText,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = palette.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
          )
          Icon(
            Icons.Rounded.KeyboardArrowDown,
            contentDescription = "Select Level",
            tint = palette.text,
            modifier = Modifier.size(16.dp),
          )
        }
      }

      Surface(
        modifier = Modifier.height(40.dp),
        shape = CircleShape,
        color = palette.surface,
        border = BorderStroke(1.dp, palette.border),
        shadowElevation = 2.dp,
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Icon(
            Icons.Rounded.Schedule,
            contentDescription = "Timer",
            tint = palette.accent,
            modifier = Modifier.size(15.dp),
          )
          Text(
            text = formatElapsedTime(uiState.elapsedMs),
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = palette.text,
          )
        }
      }
    }

    Spacer(modifier = Modifier.size(6.dp))

    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      TopIconButton(
        icon = if (uiState.isMuted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
        contentDescription = "Toggle Sound",
        palette = palette,
        active = false,
        onClick = onToggleMute,
        testTag = "mute_button",
      )
      TopIconButton(
        icon = if (uiState.isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
        contentDescription = "Toggle Dark Mode",
        palette = palette,
        active = false,
        onClick = onToggleTheme,
        testTag = "theme_button",
      )
      TopIconButton(
        icon = Icons.Rounded.Edit,
        contentDescription = "Level Editor",
        palette = palette,
        active = uiState.mode == GameMode.EDITOR,
        onClick = onToggleEditor,
        testTag = "editor_toggle_button",
      )
    }
  }
}

@Composable
private fun TopIconButton(
  icon: ImageVector,
  contentDescription: String,
  palette: ArrowPalette,
  active: Boolean,
  onClick: () -> Unit,
  testTag: String,
) {
  Surface(
    modifier = Modifier
      .size(40.dp)
      .clip(RoundedCornerShape(12.dp))
      .clickable(onClick = onClick)
      .testTag(testTag),
    shape = RoundedCornerShape(12.dp),
    color = if (active) palette.accent else palette.surface,
    border = BorderStroke(1.dp, if (active) palette.accent else palette.border),
    shadowElevation = 2.dp,
  ) {
    Box(contentAlignment = Alignment.Center) {
      Icon(
        imageVector = icon,
        contentDescription = contentDescription,
        tint = if (active) Color.White else palette.text,
        modifier = Modifier.size(19.dp),
      )
    }
  }
}

@Composable
private fun PlayStatusStrip(
  uiState: com.example.game.ArrowGameUiState,
  palette: ArrowPalette,
) {
  val animatedPct by animateFloatAsState(
    targetValue = uiState.progressPercent / 100f,
    animationSpec = tween(260),
    label = "progress",
  )

  Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 2.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = buildAnnotatedString {
          append("Cleared: ")
          withStyle(SpanStyle(color = palette.text, fontWeight = FontWeight.Bold)) {
            append("${uiState.progressPercent}%")
          }
          append(" (${uiState.clearedCount}/${uiState.totalArrows})")
        },
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        color = palette.textMuted,
      )
      Text(
        text = buildAnnotatedString {
          append("Moves: ")
          withStyle(SpanStyle(color = palette.text, fontWeight = FontWeight.Bold)) {
            append("${uiState.moves}")
          }
          append(" · Best: ")
          withStyle(SpanStyle(color = palette.text, fontWeight = FontWeight.Bold)) {
            val best = uiState.bestTimeForCurrent
            append(if (best != null) formatElapsedTime(best) else "--:--")
          }
        },
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        color = palette.textMuted,
      )
    }

    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(7.dp)
        .clip(CircleShape)
        .background(palette.border),
    ) {
      Box(
        modifier = Modifier
          .fillMaxWidth(animatedPct.coerceIn(0f, 1f))
          .height(7.dp)
          .clip(CircleShape)
          .background(Brush.horizontalGradient(listOf(palette.accent, Color(0xFF9B7BFF)))),
      )
    }
  }
}

@Composable
private fun EditorControlsBar(
  uiState: com.example.game.ArrowGameUiState,
  palette: ArrowPalette,
  onMinusSize: () -> Unit,
  onPlusSize: () -> Unit,
  onOpenJson: () -> Unit,
  onClear: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = palette.surface,
    border = BorderStroke(1.dp, palette.border),
    shadowElevation = 2.dp,
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text("Grid:", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = palette.text)
          Surface(
            modifier = Modifier
              .size(32.dp)
              .clip(RoundedCornerShape(8.dp))
              .clickable(onClick = onMinusSize)
              .testTag("editor_size_minus"),
            shape = RoundedCornerShape(8.dp),
            color = palette.surfaceSubtle,
            border = BorderStroke(1.dp, palette.border),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(Icons.Rounded.Remove, contentDescription = "Decrease Grid Size", tint = palette.text, modifier = Modifier.size(16.dp))
            }
          }
          Text("${uiState.editorSize} × ${uiState.editorSize}", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = palette.text)
          Surface(
            modifier = Modifier
              .size(32.dp)
              .clip(RoundedCornerShape(8.dp))
              .clickable(onClick = onPlusSize)
              .testTag("editor_size_plus"),
            shape = RoundedCornerShape(8.dp),
            color = palette.surfaceSubtle,
            border = BorderStroke(1.dp, palette.border),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(Icons.Rounded.Add, contentDescription = "Increase Grid Size", tint = palette.text, modifier = Modifier.size(16.dp))
            }
          }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          OutlinedButton(
            onClick = onOpenJson,
            modifier = Modifier.height(34.dp).testTag("editor_json_button"),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, palette.border),
            contentPadding = PaddingValues(horizontal = 10.dp),
          ) {
            Text("JSON", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = palette.text)
          }
          OutlinedButton(
            onClick = onClear,
            modifier = Modifier.height(34.dp).testTag("editor_clear_button"),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, palette.border),
            contentPadding = PaddingValues(horizontal = 10.dp),
          ) {
            Text("Clear", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = palette.danger)
          }
        }
      }

      Text(
        text = "Drag across adjacent dots to draw an arrow path. Tap an existing arrow to delete it.",
        fontSize = 11.5.sp,
        color = palette.textMuted,
      )

      when (val v = uiState.validationState) {
        is ValidationState.Valid -> {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(10.dp))
              .background(palette.successSoft)
              .padding(horizontal = 10.dp, vertical = 7.dp),
          ) {
            Text(v.message, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.success)
          }
        }
        is ValidationState.Invalid -> {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(10.dp))
              .background(palette.dangerSoft)
              .padding(horizontal = 10.dp, vertical = 7.dp),
          ) {
            Text(v.message, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.danger)
          }
        }
        ValidationState.None -> Unit
      }
    }
  }
}

@Composable
private fun BottomActionButton(
  icon: ImageVector,
  label: String,
  palette: ArrowPalette,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  primary: Boolean = false,
  accentOutline: Boolean = false,
  onClick: () -> Unit,
) {
  val container = when {
    primary -> palette.accent
    accentOutline -> palette.accentSoft
    else -> palette.surface
  }
  val content = when {
    primary -> Color.White
    accentOutline -> palette.accent
    else -> palette.text
  }
  val border = when {
    primary || accentOutline -> palette.accent
    else -> palette.border
  }

  Surface(
    modifier = modifier
      .height(52.dp)
      .clip(RoundedCornerShape(14.dp))
      .clickable(enabled = enabled, onClick = onClick),
    shape = RoundedCornerShape(14.dp),
    color = container.copy(alpha = if (enabled) 1f else 0.45f),
    border = BorderStroke(1.dp, border.copy(alpha = if (enabled) 1f else 0.45f)),
    shadowElevation = if (enabled) 2.dp else 0.dp,
  ) {
    Column(
      modifier = Modifier.fillMaxSize().padding(4.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = label,
        tint = content.copy(alpha = if (enabled) 1f else 0.45f),
        modifier = Modifier.size(19.dp),
      )
      Spacer(modifier = Modifier.height(2.dp))
      Text(
        text = label,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        color = content.copy(alpha = if (enabled) 1f else 0.45f),
        maxLines = 1,
      )
    }
  }
}
