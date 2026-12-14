package com.example.game

import android.app.Application
import android.content.Context
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

enum class GameMode { PLAY, EDITOR }
enum class AnimType { NONE, ESCAPE, BUMP }

data class ActiveArrow(
  val id: Int,
  val cells: List<GridCell>,
  val animType: AnimType = AnimType.NONE,
  val animStartMs: Long = 0L,
  val animDurMs: Long = 0L,
  val bumpDist: Float = 0f,
)

data class UndoSnapshot(
  val arrows: List<ActiveArrow>,
  val moves: Int,
)

sealed interface ValidationState {
  data object None : ValidationState
  data class Valid(val message: String) : ValidationState
  data class Invalid(val message: String) : ValidationState
}

data class VictoryState(
  val level: ArrowLevel,
  val elapsedMs: Long,
  val moves: Int,
  val bestMs: Long,
  val isNewBest: Boolean,
  val isTestingCustom: Boolean,
  val hasNextCampaign: Boolean,
)

data class ArrowGameUiState(
  val mode: GameMode = GameMode.PLAY,
  val isDarkTheme: Boolean = false,
  val isMuted: Boolean = false,
  val currentLevelIndex: Int = 0,
  val activeLevel: ArrowLevel = ArrowEngine.HANDCRAFTED_LEVELS.first(),
  val isTestingCustom: Boolean = false,
  val gridSize: Int = ArrowEngine.HANDCRAFTED_LEVELS.first().size,
  val arrows: List<ActiveArrow> = emptyList(),
  val totalArrows: Int = 0,
  val moves: Int = 0,
  val canUndo: Boolean = false,
  val hintId: Int? = null,
  val flashId: Int? = null,
  val flashUntilMs: Long = 0L,
  val elapsedMs: Long = 0L,
  val statsMap: Map<String, LevelStats> = emptyMap(),
  val savedCustomLevels: List<ArrowLevel> = emptyList(),
  // Modals & notifications
  val showLevelSelector: Boolean = false,
  val victoryState: VictoryState? = null,
  val showJsonModal: Boolean = false,
  val toastMessage: String? = null,
  // Editor state
  val editorSize: Int = 7,
  val editorName: String = "My Custom Level",
  val editorArrows: List<List<GridCell>> = emptyList(),
  val editorDeadlockedIds: Set<Int> = emptySet(),
  val validationState: ValidationState = ValidationState.None,
) {
  val activeRemainingCount: Int
    get() = arrows.count { it.animType != AnimType.ESCAPE }

  val clearedCount: Int
    get() = (totalArrows - activeRemainingCount).coerceAtLeast(0)

  val progressPercent: Int
    get() = if (totalArrows > 0) ((clearedCount * 100f) / totalArrows).toInt().coerceIn(0, 100) else 100

  val bestTimeForCurrent: Long?
    get() = statsMap[activeLevel.id]?.bestMs
}

class ArrowGameViewModel(application: Application) : AndroidViewModel(application) {

  private val prefs = application.getSharedPreferences("arrow_escape_prefs", Context.MODE_PRIVATE)
  private val sound = SoundSynthesizer()

  private val _uiState = MutableStateFlow(ArrowGameUiState())
  val uiState: StateFlow<ArrowGameUiState> = _uiState.asStateFlow()

  private var undoStack = mutableListOf<UndoSnapshot>()
  private var timerStarted = false
  private var timerRunning = false
  private var accumulatedMs = 0L
  private var lastTickMs = 0L
  private var timerJob: Job? = null
  private var toastJob: Job? = null
  private var victoryJob: Job? = null

  init {
    val savedMuted = prefs.getBoolean(KEY_MUTED, false)
    val savedDark = prefs.getBoolean(KEY_DARK, false)
    sound.muted = savedMuted

    val stats = loadStatsFromPrefs()
    val customLevels = loadCustomLevelsFromPrefs()

    _uiState.update {
      it.copy(
        isDarkTheme = savedDark,
        isMuted = savedMuted,
        statsMap = stats,
        savedCustomLevels = customLevels,
      )
    }
    loadLevel(ArrowEngine.HANDCRAFTED_LEVELS.first(), index = 0, isCustomTest = false)
  }

  fun initDefaultThemeIfUnset(systemDark: Boolean) {
    if (!prefs.contains(KEY_DARK)) {
      _uiState.update { it.copy(isDarkTheme = systemDark) }
    }
  }

  fun toggleTheme() {
    val next = !_uiState.value.isDarkTheme
    prefs.edit().putBoolean(KEY_DARK, next).apply()
    _uiState.update { it.copy(isDarkTheme = next) }
    sound.playTick(500.0)
  }

  fun toggleMute() {
    val next = !_uiState.value.isMuted
    sound.muted = next
    prefs.edit().putBoolean(KEY_MUTED, next).apply()
    _uiState.update { it.copy(isMuted = next) }
    if (!next) sound.playTick(600.0)
  }

  fun loadLevel(level: ArrowLevel, index: Int = -1, isCustomTest: Boolean = false) {
    victoryJob?.cancel()
    undoStack.clear()
    resetTimer()

    val entities = level.arrows.mapIndexed { idx, cells ->
      ActiveArrow(id = idx, cells = cells)
    }

    _uiState.update {
      it.copy(
        mode = GameMode.PLAY,
        currentLevelIndex = index,
        activeLevel = level,
        isTestingCustom = isCustomTest,
        gridSize = level.size,
        arrows = entities,
        totalArrows = entities.size,
        moves = 0,
        canUndo = false,
        hintId = null,
        flashId = null,
        flashUntilMs = 0L,
        elapsedMs = 0L,
        showLevelSelector = false,
        victoryState = null,
        showJsonModal = false,
      )
    }
  }

  fun restartCurrentLevel() {
    sound.playTick(440.0)
    val s = _uiState.value
    loadLevel(s.activeLevel, s.currentLevelIndex, s.isTestingCustom)
  }

  fun startProceduralLevel(size: Int, diffLabel: String) {
    sound.playTick(560.0)
    val lvl = ArrowEngine.generateProceduralLevel(size, diffLabel)
    loadLevel(lvl, index = -1, isCustomTest = false)
  }

  fun attemptPullArrow(arrowId: Int) {
    val s = _uiState.value
    if (s.mode != GameMode.PLAY) return
    val arrow = s.arrows.find { it.id == arrowId } ?: return
    if (arrow.animType == AnimType.ESCAPE) return

    startTimerIfNeeded()
    val now = SystemClock.uptimeMillis()

    val activeOnly = s.arrows.filter { it.animType != AnimType.ESCAPE }
    val activeEntities = activeOnly.map { ArrowEntity(it.id, it.cells) }
    val ray = ArrowEngine.checkArrowRay(ArrowEntity(arrow.id, arrow.cells), activeEntities, s.gridSize)

    if (ray.clear) {
      undoStack.add(
        UndoSnapshot(
          arrows = activeOnly.map { it.copy(animType = AnimType.NONE, animStartMs = 0L, animDurMs = 0L, bumpDist = 0f) },
          moves = s.moves,
        )
      )
      val dur = 310L + arrow.cells.size * 22L
      val updatedArrows = s.arrows.map {
        if (it.id == arrowId) {
          it.copy(animType = AnimType.ESCAPE, animStartMs = now, animDurMs = dur)
        } else {
          it
        }
      }
      val newMoves = s.moves + 1
      val remainingAfter = activeOnly.size - 1
      val progressRatio = if (s.totalArrows > 0) (s.totalArrows - remainingAfter).toFloat() / s.totalArrows else 1f

      sound.playEscape(progressRatio)

      _uiState.update {
        it.copy(
          arrows = updatedArrows,
          moves = newMoves,
          canUndo = undoStack.isNotEmpty(),
          hintId = if (it.hintId == arrowId) null else it.hintId,
        )
      }

      if (remainingAfter == 0) {
        pauseTimer()
        victoryJob?.cancel()
        victoryJob = viewModelScope.launch {
          delay(350L)
          onLevelCleared()
        }
      }
    } else {
      val bumpDist = (ray.dist * 0.35f).coerceIn(0.18f, 0.36f)
      val updatedArrows = s.arrows.map {
        if (it.id == arrowId) {
          it.copy(animType = AnimType.BUMP, animStartMs = now, animDurMs = 280L, bumpDist = bumpDist)
        } else {
          it
        }
      }
      sound.playBlocked()
      _uiState.update {
        it.copy(
          arrows = updatedArrows,
          moves = it.moves + 1,
          flashId = ray.blockerId,
          flashUntilMs = now + 450L,
        )
      }
      if (ray.selfBlocked) {
        showToast("Blocked by itself!")
      }
    }
  }

  fun pruneFinishedAnimations(nowMs: Long) {
    val current = _uiState.value.arrows
    var changed = false
    val next = ArrayList<ActiveArrow>(current.size)
    for (a in current) {
      when (a.animType) {
        AnimType.ESCAPE if nowMs - a.animStartMs >= a.animDurMs -> {
          changed = true
        }
        AnimType.BUMP if nowMs - a.animStartMs >= a.animDurMs -> {
          changed = true
          next.add(a.copy(animType = AnimType.NONE))
        }
        else -> next.add(a)
      }
    }
    if (changed || (_uiState.value.flashId != null && nowMs >= _uiState.value.flashUntilMs)) {
      _uiState.update {
        it.copy(
          arrows = if (changed) next else it.arrows,
          flashId = if (nowMs >= it.flashUntilMs) null else it.flashId,
        )
      }
    }
  }

  fun undoMove() {
    if (_uiState.value.mode != GameMode.PLAY || undoStack.isEmpty()) return
    val snap = undoStack.removeAt(undoStack.lastIndex)
    sound.playTick(440.0)
    _uiState.update {
      it.copy(
        arrows = snap.arrows,
        moves = snap.moves,
        canUndo = undoStack.isNotEmpty(),
        hintId = null,
        flashId = null,
      )
    }
  }

  fun triggerHint() {
    val s = _uiState.value
    if (s.mode != GameMode.PLAY) return
    val active = s.arrows.filter { it.animType != AnimType.ESCAPE }.map { ArrowEntity(it.id, it.cells) }
    if (active.isEmpty()) return

    var bestId: Int? = null
    var bestUnlockScore = -1

    for (cand in active) {
      if (!ArrowEngine.checkArrowRay(cand, active, s.gridSize).clear) continue
      val withoutCand = active.filter { it.id != cand.id }
      var unlocks = 0
      for (other in withoutCand) {
        if (!ArrowEngine.checkArrowRay(other, active, s.gridSize).clear &&
          ArrowEngine.checkArrowRay(other, withoutCand, s.gridSize).clear
        ) {
          unlocks++
        }
      }
      if (unlocks > bestUnlockScore) {
        bestUnlockScore = unlocks
        bestId = cand.id
      }
    }

    if (bestId != null) {
      sound.playHint()
      _uiState.update { it.copy(hintId = bestId) }
      showToast("Tap or swipe the glowing arrow")
    } else {
      showToast("No valid moves — deadlock!")
    }
  }

  private fun onLevelCleared() {
    sound.playWin()
    val s = _uiState.value
    val elapsed = accumulatedMs
    val lvl = s.activeLevel
    val prev = s.statsMap[lvl.id]
    val isNewBest = prev == null || elapsed < prev.bestMs
    val updatedStats = LevelStats(
      bestMs = if (isNewBest) elapsed else prev!!.bestMs,
      bestMoves = if (prev != null) minOf(prev.bestMoves, s.moves) else s.moves,
      solved = true,
    )
    val nextMap = s.statsMap.toMutableMap().apply { put(lvl.id, updatedStats) }
    saveStatsToPrefs(nextMap)

    val hasNextCampaign = !s.isTestingCustom &&
      s.currentLevelIndex >= 0 &&
      s.currentLevelIndex < ArrowEngine.HANDCRAFTED_LEVELS.lastIndex

    _uiState.update {
      it.copy(
        statsMap = nextMap,
        elapsedMs = elapsed,
        victoryState = VictoryState(
          level = lvl,
          elapsedMs = elapsed,
          moves = s.moves,
          bestMs = updatedStats.bestMs,
          isNewBest = isNewBest,
          isTestingCustom = s.isTestingCustom,
          hasNextCampaign = hasNextCampaign,
        ),
      )
    }
  }

  fun onVictoryNext() {
    val v = _uiState.value.victoryState ?: return
    if (v.isTestingCustom) {
      enterEditorMode()
      return
    }
    val idx = _uiState.value.currentLevelIndex
    if (idx in 0 until ArrowEngine.HANDCRAFTED_LEVELS.lastIndex) {
      val nextIdx = idx + 1
      loadLevel(ArrowEngine.HANDCRAFTED_LEVELS[nextIdx], index = nextIdx, isCustomTest = false)
    } else {
      val size = v.level.size.coerceIn(6, 10)
      val diff = when {
        size <= 6 -> "Easy"
        size <= 8 -> "Medium"
        else -> "Hard"
      }
      startProceduralLevel(size, diff)
    }
  }

  fun saveVictoryCustomLevel() {
    val v = _uiState.value.victoryState ?: return
    saveCustomLevelToList(v.level)
    showToast("Saved to Custom Levels!")
  }

  // ---- Modals & Lifecycle ----
  fun openLevelSelector() {
    sound.playTick(520.0)
    pauseTimer()
    _uiState.update { it.copy(showLevelSelector = true) }
  }

  fun closeAllModals() {
    _uiState.update {
      it.copy(
        showLevelSelector = false,
        victoryState = null,
        showJsonModal = false,
      )
    }
    resumeTimerIfActive()
  }

  fun onAppPaused() {
    pauseTimer()
  }

  fun onAppResumed() {
    resumeTimerIfActive()
  }

  // ---- Editor Actions ----
  fun toggleEditorMode() {
    sound.playTick(520.0)
    if (_uiState.value.mode == GameMode.PLAY) {
      enterEditorMode()
    } else {
      exitEditorMode()
    }
  }

  fun enterEditorMode() {
    pauseTimer()
    _uiState.update {
      it.copy(
        mode = GameMode.EDITOR,
        victoryState = null,
        showLevelSelector = false,
        showJsonModal = false,
        editorDeadlockedIds = emptySet(),
        validationState = ValidationState.None,
      )
    }
  }

  fun exitEditorMode() {
    _uiState.update { it.copy(mode = GameMode.PLAY) }
    resumeTimerIfActive()
  }

  fun adjustEditorSize(delta: Int) {
    val current = _uiState.value.editorSize
    val next = (current + delta).coerceIn(6, 12)
    if (next == current) return
    sound.playTick(if (delta > 0) 550.0 else 450.0)
    _uiState.update { s ->
      s.copy(
        editorSize = next,
        editorArrows = s.editorArrows.filter { path -> path.all { it.r < next && it.c < next } },
        editorDeadlockedIds = emptySet(),
        validationState = ValidationState.None,
      )
    }
  }

  fun addEditorArrow(path: List<GridCell>) {
    if (path.size < 2) return
    sound.playEscape(0.4f)
    _uiState.update {
      it.copy(
        editorArrows = it.editorArrows + listOf(path),
        editorDeadlockedIds = emptySet(),
        validationState = ValidationState.None,
      )
    }
  }

  fun deleteEditorArrow(index: Int) {
    val list = _uiState.value.editorArrows
    if (index !in list.indices) return
    sound.playTick(310.0)
    _uiState.update {
      it.copy(
        editorArrows = list.filterIndexed { i, _ -> i != index },
        editorDeadlockedIds = emptySet(),
        validationState = ValidationState.None,
      )
    }
    showToast("Arrow deleted")
  }

  fun undoEditorArrow() {
    val list = _uiState.value.editorArrows
    if (list.isEmpty()) return
    sound.playTick(400.0)
    _uiState.update {
      it.copy(
        editorArrows = list.dropLast(1),
        editorDeadlockedIds = emptySet(),
        validationState = ValidationState.None,
      )
    }
  }

  fun clearEditorBoard() {
    sound.playTick(320.0)
    _uiState.update {
      it.copy(
        editorArrows = emptyList(),
        editorDeadlockedIds = emptySet(),
        validationState = ValidationState.None,
      )
    }
  }

  fun playDrawStepTick(stepCount: Int) {
    sound.playTick(480.0 + stepCount * 30.0)
  }

  fun validateEditorBoard(silent: Boolean = false): Boolean {
    val s = _uiState.value
    if (s.editorArrows.isEmpty()) {
      _uiState.update {
        it.copy(
          editorDeadlockedIds = emptySet(),
          validationState = ValidationState.Invalid("Draw at least one arrow to validate."),
        )
      }
      return false
    }

    val res = ArrowEngine.solveBoard(s.editorArrows, s.editorSize)
    return if (res.solvable) {
      if (!silent) sound.playHint()
      _uiState.update {
        it.copy(
          editorDeadlockedIds = emptySet(),
          validationState = ValidationState.Valid("Solvable! (${s.editorArrows.size} arrows, 0 deadlocks)"),
        )
      }
      true
    } else {
      if (!silent) sound.playBlocked()
      _uiState.update {
        it.copy(
          editorDeadlockedIds = res.deadlockedIds.toSet(),
          validationState = ValidationState.Invalid("Deadlock detected: ${res.deadlockedIds.size} arrow(s) blocked (red)."),
        )
      }
      false
    }
  }

  fun playCustomEditorLevel() {
    val s = _uiState.value
    if (s.editorArrows.isEmpty()) {
      showToast("Draw at least one arrow first")
      return
    }
    if (!validateEditorBoard(silent = true)) {
      sound.playBlocked()
      showToast("Fix red deadlocked arrows first")
      return
    }
    sound.playTick(600.0)
    val payload = currentEditorLevelPayload()
    loadLevel(payload, index = -1, isCustomTest = true)
  }

  fun openJsonModal() {
    pauseTimer()
    _uiState.update { it.copy(showJsonModal = true) }
  }

  fun updateEditorName(name: String) {
    _uiState.update { it.copy(editorName = name) }
  }

  fun currentEditorLevelPayload(): ArrowLevel {
    val s = _uiState.value
    return ArrowLevel(
      id = "custom_${System.currentTimeMillis()}",
      name = s.editorName.trim().ifEmpty { "Custom Puzzle" },
      difficulty = "Custom",
      size = s.editorSize,
      arrows = s.editorArrows,
    )
  }

  fun importEditorJson(rawText: String): String? {
    val parsed = ArrowEngine.parseLevelJson(rawText)
    return parsed.fold(
      onSuccess = { lvl ->
        _uiState.update {
          it.copy(
            editorSize = lvl.size.coerceIn(6, 12),
            editorName = lvl.name,
            editorArrows = lvl.arrows,
            editorDeadlockedIds = emptySet(),
            showJsonModal = false,
          )
        }
        validateEditorBoard(silent = true)
        showToast("Custom level imported!")
        null
      },
      onFailure = { err ->
        err.message ?: "Invalid JSON format."
      }
    )
  }

  fun saveEditorToCustomList(nameOverride: String? = null): Boolean {
    if (nameOverride != null) {
      _uiState.update { it.copy(editorName = nameOverride) }
    }
    if (!validateEditorBoard(silent = true)) {
      showToast("Make sure the level is solvable first")
      return false
    }
    saveCustomLevelToList(currentEditorLevelPayload())
    _uiState.update { it.copy(showJsonModal = false) }
    showToast("Saved to Custom Levels!")
    return true
  }

  fun deleteSavedCustomLevel(index: Int) {
    val next = _uiState.value.savedCustomLevels.filterIndexed { i, _ -> i != index }
    saveCustomLevelsToPrefs(next)
    _uiState.update { it.copy(savedCustomLevels = next) }
  }

  fun handleBackPressed(): Boolean {
    val s = _uiState.value
    if (s.showLevelSelector || s.victoryState != null || s.showJsonModal) {
      closeAllModals()
      return true
    }
    if (s.mode == GameMode.EDITOR) {
      exitEditorMode()
      return true
    }
    return false
  }

  fun showToast(msg: String) {
    toastJob?.cancel()
    _uiState.update { it.copy(toastMessage = msg) }
    toastJob = viewModelScope.launch {
      delay(2100L)
      _uiState.update { it.copy(toastMessage = null) }
    }
  }

  // ---- Timer Helpers ----
  private fun startTimerIfNeeded() {
    if (!timerStarted) {
      timerStarted = true
      timerRunning = true
      lastTickMs = SystemClock.uptimeMillis()
      startTimerLoop()
    } else if (!timerRunning) {
      timerRunning = true
      lastTickMs = SystemClock.uptimeMillis()
      startTimerLoop()
    }
  }

  private fun pauseTimer() {
    if (timerRunning) {
      accumulatedMs += SystemClock.uptimeMillis() - lastTickMs
      timerRunning = false
      timerJob?.cancel()
      _uiState.update { it.copy(elapsedMs = accumulatedMs) }
    }
  }

  private fun resumeTimerIfActive() {
    val s = _uiState.value
    val anyModal = s.showLevelSelector || s.victoryState != null || s.showJsonModal
    if (s.mode == GameMode.PLAY && timerStarted && !timerRunning && !anyModal && s.activeRemainingCount > 0) {
      timerRunning = true
      lastTickMs = SystemClock.uptimeMillis()
      startTimerLoop()
    }
  }

  private fun resetTimer() {
    timerStarted = false
    timerRunning = false
    accumulatedMs = 0L
    lastTickMs = 0L
    timerJob?.cancel()
  }

  private fun startTimerLoop() {
    timerJob?.cancel()
    timerJob = viewModelScope.launch {
      while (timerRunning) {
        val current = accumulatedMs + (SystemClock.uptimeMillis() - lastTickMs)
        _uiState.update { it.copy(elapsedMs = current) }
        delay(200L)
      }
    }
  }

  // ---- Persistence Helpers ----
  private fun saveCustomLevelToList(level: ArrowLevel) {
    val next = (listOf(level) + _uiState.value.savedCustomLevels).take(20)
    saveCustomLevelsToPrefs(next)
    _uiState.update { it.copy(savedCustomLevels = next) }
  }

  private fun loadStatsFromPrefs(): Map<String, LevelStats> {
    val raw = prefs.getString(KEY_STATS, null) ?: return emptyMap()
    return runCatching {
      val obj = JSONObject(raw)
      val out = mutableMapOf<String, LevelStats>()
      for (key in obj.keys()) {
        val item = obj.getJSONObject(key)
        out[key] = LevelStats(
          bestMs = item.getLong("bestMs"),
          bestMoves = item.getInt("bestMoves"),
          solved = item.optBoolean("solved", true),
        )
      }
      out
    }.getOrDefault(emptyMap())
  }

  private fun saveStatsToPrefs(map: Map<String, LevelStats>) {
    val root = JSONObject()
    for ((k, v) in map) {
      root.put(
        k,
        JSONObject().apply {
          put("bestMs", v.bestMs)
          put("bestMoves", v.bestMoves)
          put("solved", v.solved)
        }
      )
    }
    prefs.edit().putString(KEY_STATS, root.toString()).apply()
  }

  private fun loadCustomLevelsFromPrefs(): List<ArrowLevel> {
    val raw = prefs.getString(KEY_CUSTOM, null) ?: return emptyList()
    return runCatching {
      val arr = JSONArray(raw)
      (0 until arr.length()).mapNotNull { idx ->
        ArrowEngine.parseLevelJson(arr.getJSONObject(idx).toString()).getOrNull()
      }
    }.getOrDefault(emptyList())
  }

  private fun saveCustomLevelsToPrefs(list: List<ArrowLevel>) {
    val arr = JSONArray()
    for (lvl in list) {
      arr.put(JSONObject(ArrowEngine.levelToJson(lvl)))
    }
    prefs.edit().putString(KEY_CUSTOM, arr.toString()).apply()
  }

  companion object {
    private const val KEY_STATS = "stats_v1"
    private const val KEY_CUSTOM = "custom_v1"
    private const val KEY_MUTED = "muted_v1"
    private const val KEY_DARK = "dark_v1"
  }
}

fun formatElapsedTime(ms: Long): String {
  val totalSec = (ms / 1000L).coerceAtLeast(0L)
  val m = (totalSec / 60L).toString().padStart(2, '0')
  val s = (totalSec % 60L).toString().padStart(2, '0')
  return "$m:$s"
}
