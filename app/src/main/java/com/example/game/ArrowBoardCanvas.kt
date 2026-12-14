package com.example.game

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

private data class Particle(
  var x: Float,
  var y: Float,
  var vx: Float,
  var vy: Float,
  var life: Float,
  val size: Float,
  val color: Color,
)

private data class BoardLayout(
  val sizePx: Float,
  val gridSize: Int,
  val padPx: Float,
  val stepPx: Float,
)

@Composable
fun ArrowBoardCanvas(
  uiState: ArrowGameUiState,
  palette: ArrowPalette,
  onPullArrow: (Int) -> Unit,
  onPruneAnimations: (Long) -> Unit,
  onEditorAddArrow: (List<GridCell>) -> Unit,
  onEditorDeleteArrow: (Int) -> Unit,
  onEditorDrawTick: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  var frameNowMs by remember { mutableLongStateOf(SystemClock.uptimeMillis()) }
  val particles = remember { mutableStateListOf<Particle>() }
  val spawnedEscapeIds = remember { mutableSetOf<Int>() }
  var editorDrawingPath by remember { mutableStateOf<List<GridCell>?>(null) }

  val hasAnimations = uiState.arrows.any { it.animType != AnimType.NONE } ||
    uiState.hintId != null ||
    uiState.flashId != null ||
    particles.isNotEmpty()

  LaunchedEffect(hasAnimations) {
    if (hasAnimations) {
      while (true) {
        withFrameMillis {
          val now = SystemClock.uptimeMillis()
          frameNowMs = now
          onPruneAnimations(now)
          // Step particles
          val iter = particles.listIterator()
          while (iter.hasNext()) {
            val p = iter.next()
            p.x += p.vx
            p.y += p.vy
            p.vx *= 0.94f
            p.vy *= 0.94f
            p.life *= 0.91f
            if (p.life <= 0.03f) iter.remove()
          }
        }
      }
    }
  }

  BoxWithConstraints(modifier = modifier) {
    val gridSize = if (uiState.mode == GameMode.EDITOR) uiState.editorSize else uiState.gridSize

    // Spawn exit particles when a new arrow starts escaping
    LaunchedEffect(uiState.arrows, constraints.maxWidth, constraints.maxHeight) {
      val sidePx = min(constraints.maxWidth, constraints.maxHeight).toFloat()
      if (sidePx <= 0f) return@LaunchedEffect
      val layout = computeLayout(sidePx, gridSize)
      val currentEscaping = uiState.arrows.filter { it.animType == AnimType.ESCAPE }
      val currentIds = currentEscaping.map { it.id }.toSet()
      spawnedEscapeIds.retainAll(currentIds)

      for (arr in currentEscaping) {
        if (spawnedEscapeIds.add(arr.id)) {
          val (dr, dc) = ArrowEngine.getDirection(arr.cells)
          val head = arr.cells.last()
          val origin = gridToPixel(head.r + dr * 0.4f, head.c + dc * 0.4f, layout)
          val baseAngle = atan2(dr.toDouble(), dc.toDouble())
          repeat(9) { idx ->
            val angle = baseAngle + (Random.nextDouble() - 0.5) * 1.4
            val speed = 2.0f + Random.nextFloat() * 3.8f
            particles.add(
              Particle(
                x = origin.x,
                y = origin.y,
                vx = (cos(angle) * speed).toFloat(),
                vy = (sin(angle) * speed).toFloat(),
                life = 1f,
                size = 3.5f + Random.nextFloat() * 3.5f,
                color = if (idx % 2 == 0) palette.accent else palette.accentSoftParticle,
              )
            )
          }
        }
      }
    }

    Canvas(
      modifier = Modifier
        .fillMaxSize()
        .testTag("game_board_canvas")
        .pointerInput(uiState.mode, uiState.gridSize, uiState.editorSize, uiState.arrows, uiState.editorArrows) {
          awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            down.consume()
            val layout = computeLayout(min(size.width, size.height).toFloat(), gridSize)

            if (uiState.mode == GameMode.PLAY) {
              val active = uiState.arrows.filter { it.animType != AnimType.ESCAPE }
              val hitId = findArrowAtPixel(down.position, active.map { it.id to it.cells }, layout)
              var triggered = false
              val startPos = down.position
              var lastPos = startPos

              while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) {
                  change.consume()
                  if (!triggered && hitId != null) {
                    val dist = hypot(change.position.x - startPos.x, change.position.y - startPos.y)
                    if (dist < 32f) {
                      onPullArrow(hitId)
                    }
                  }
                  break
                }
                lastPos = change.position
                if (!triggered && hitId != null) {
                  val dx = lastPos.x - startPos.x
                  val dy = lastPos.y - startPos.y
                  val dist = hypot(dx, dy)
                  if (dist >= 20f) {
                    val arrow = active.find { it.id == hitId }
                    if (arrow != null) {
                      val (dr, dc) = ArrowEngine.getDirection(arrow.cells)
                      val dot = (dx * dc + dy * dr) / dist
                      if (dot > 0.35f) {
                        triggered = true
                        onPullArrow(hitId)
                      }
                    }
                  }
                }
                change.consume()
              }
            } else {
              // EDITOR GESTURE: drag across dots to draw, or tap existing arrow to delete
              val startCell = pixelToNearestGrid(down.position, layout)
              val occupiedSet = uiState.editorArrows.flatten().toHashSet()
              var didDragPath = false

              if (startCell != null && startCell !in occupiedSet) {
                editorDrawingPath = listOf(startCell)
              } else {
                editorDrawingPath = null
              }

              while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) {
                  change.consume()
                  val currentPath = editorDrawingPath
                  if (currentPath != null && currentPath.size >= 2) {
                    onEditorAddArrow(currentPath)
                  } else if (!didDragPath) {
                    val hitIdx = findArrowAtPixel(
                      change.position,
                      uiState.editorArrows.mapIndexed { idx, cells -> idx to cells },
                      layout,
                    )
                    if (hitIdx != null) {
                      onEditorDeleteArrow(hitIdx)
                    }
                  }
                  editorDrawingPath = null
                  break
                }

                val currentPath = editorDrawingPath
                if (currentPath != null) {
                  val cell = pixelToNearestGrid(change.position, layout)
                  if (cell != null && cell != currentPath.last()) {
                    if (currentPath.size >= 2 && cell == currentPath[currentPath.size - 2]) {
                      editorDrawingPath = currentPath.dropLast(1)
                      onEditorDrawTick(editorDrawingPath?.size ?: 0)
                    } else {
                      val last = currentPath.last()
                      val manhattan = abs(cell.r - last.r) + abs(cell.c - last.c)
                      if (manhattan == 1 && cell !in occupiedSet && cell !in currentPath) {
                        val nextPath = currentPath + cell
                        editorDrawingPath = nextPath
                        didDragPath = true
                        onEditorDrawTick(nextPath.size)
                      }
                    }
                  }
                }
                change.consume()
              }
            }
          }
        }
    ) {
      val now = if (hasAnimations) frameNowMs else SystemClock.uptimeMillis()
      val layout = computeLayout(min(size.width, size.height), gridSize)
      val lineWidth = (layout.stepPx * 0.165f).coerceIn(9f, 20f)
      val dotRadius = (layout.stepPx * 0.082f).coerceIn(4.5f, 10f)

      // 1. Dotted Grid
      for (r in 0 until layout.gridSize) {
        for (c in 0 until layout.gridSize) {
          val pt = gridToPixel(r.toFloat(), c.toFloat(), layout)
          drawCircle(color = palette.dot, radius = dotRadius, center = pt)
        }
      }

      if (uiState.mode == GameMode.PLAY) {
        for (arrow in uiState.arrows) {
          var slideOffset = 0f
          var alpha = 1f

          when (arrow.animType) {
            AnimType.ESCAPE -> {
              val t = ((now - arrow.animStartMs).toFloat() / arrow.animDurMs.coerceAtLeast(1L)).coerceIn(0f, 1f)
              val eased = t * t * (1.2f + 0.8f * t)
              val maxSlide = arrow.cells.size + layout.gridSize + 1.5f
              slideOffset = eased * maxSlide
              alpha = if (t > 0.72f) (1f - (t - 0.72f) / 0.28f).coerceIn(0f, 1f) else 1f
            }
            AnimType.BUMP -> {
              val t = ((now - arrow.animStartMs).toFloat() / arrow.animDurMs.coerceAtLeast(1L)).coerceIn(0f, 1f)
              slideOffset = (sin(t * PI) * arrow.bumpDist * (1f - t * 0.35f)).toFloat()
            }
            AnimType.NONE -> Unit
          }

          val pts = sampleExtendedTrack(arrow.cells, slideOffset, layout)
          val isFlashing = arrow.id == uiState.flashId && now < uiState.flashUntilMs
          val isHinted = arrow.id == uiState.hintId && arrow.animType != AnimType.ESCAPE

          var color = palette.arrow
          var width = lineWidth
          var glowColor: Color? = null

          if (isFlashing) {
            val pulse = 0.5f + 0.5f * sin((uiState.flashUntilMs - now) * 0.035f)
            color = palette.danger
            width = lineWidth * 1.12f
            glowColor = palette.danger.copy(alpha = 0.28f + 0.18f * pulse)
          } else if (isHinted) {
            val pulse = 0.5f + 0.5f * sin(now * 0.008f)
            color = palette.hint
            width = lineWidth * (1.06f + pulse * 0.14f)
            glowColor = palette.hint.copy(alpha = 0.24f + 0.22f * pulse)
          } else if (arrow.animType == AnimType.ESCAPE) {
            color = palette.accent
          }

          drawArrowPolyline(
            pts = pts,
            lineWidth = width,
            color = color.copy(alpha = alpha),
            layout = layout,
            glowColor = glowColor?.copy(alpha = glowColor.alpha * alpha),
          )
        }

        // Exit particles
        for (p in particles) {
          drawCircle(
            color = p.color.copy(alpha = p.life.coerceIn(0f, 1f)),
            radius = p.size,
            center = Offset(p.x, p.y),
          )
        }
      } else {
        // Editor Arrows
        uiState.editorArrows.forEachIndexed { idx, cells ->
          val isDead = idx in uiState.editorDeadlockedIds
          val color = if (isDead) palette.danger else palette.arrow
          val glow = if (isDead) palette.danger.copy(alpha = 0.3f) else null
          val pts = cells.map { gridToPixel(it.r.toFloat(), it.c.toFloat(), layout) }
          drawArrowPolyline(pts = pts, lineWidth = lineWidth, color = color, layout = layout, glowColor = glow)
        }

        // Live drawing preview
        val draft = editorDrawingPath
        if (!draft.isNullOrEmpty()) {
          for (cell in draft) {
            drawCircle(
              color = palette.dotActive,
              radius = dotRadius * 1.9f,
              center = gridToPixel(cell.r.toFloat(), cell.c.toFloat(), layout),
            )
          }
          if (draft.size >= 2) {
            val pts = draft.map { gridToPixel(it.r.toFloat(), it.c.toFloat(), layout) }
            drawArrowPolyline(
              pts = pts,
              lineWidth = lineWidth,
              color = palette.accent,
              layout = layout,
              glowColor = palette.accent.copy(alpha = 0.28f),
            )
          }
        }
      }
    }
  }
}

private fun computeLayout(sizePx: Float, gridSize: Int): BoardLayout {
  val pad = max(44f, sizePx * 0.088f)
  val span = max(16f, sizePx - pad * 2f)
  val step = if (gridSize > 1) span / (gridSize - 1) else span
  return BoardLayout(sizePx = sizePx, gridSize = gridSize, padPx = pad, stepPx = step)
}

private fun gridToPixel(r: Float, c: Float, layout: BoardLayout): Offset =
  Offset(layout.padPx + c * layout.stepPx, layout.padPx + r * layout.stepPx)

private fun pixelToNearestGrid(pos: Offset, layout: BoardLayout): GridCell? {
  val c = ((pos.x - layout.padPx) / layout.stepPx).roundToInt()
  val r = ((pos.y - layout.padPx) / layout.stepPx).roundToInt()
  if (r !in 0 until layout.gridSize || c !in 0 until layout.gridSize) return null
  val center = gridToPixel(r.toFloat(), c.toFloat(), layout)
  val dist = hypot(pos.x - center.x, pos.y - center.y)
  return if (dist <= layout.stepPx * 0.48f) GridCell(r, c) else null
}

private fun distPointToSegment(p: Offset, a: Offset, b: Offset): Float {
  val dx = b.x - a.x
  val dy = b.y - a.y
  val lenSq = dx * dx + dy * dy
  if (lenSq == 0f) return hypot(p.x - a.x, p.y - a.y)
  val t = (((p.x - a.x) * dx + (p.y - a.y) * dy) / lenSq).coerceIn(0f, 1f)
  return hypot(p.x - (a.x + t * dx), p.y - (a.y + t * dy))
}

private fun findArrowAtPixel(
  pos: Offset,
  arrows: List<Pair<Int, List<GridCell>>>,
  layout: BoardLayout,
): Int? {
  val hitRadius = max(36f, layout.stepPx * 0.46f)
  var bestId: Int? = null
  var bestDist = Float.MAX_VALUE
  for ((id, cells) in arrows) {
    for (s in 0 until cells.size - 1) {
      val a = gridToPixel(cells[s].r.toFloat(), cells[s].c.toFloat(), layout)
      val b = gridToPixel(cells[s + 1].r.toFloat(), cells[s + 1].c.toFloat(), layout)
      val d = distPointToSegment(pos, a, b)
      if (d < hitRadius && d < bestDist) {
        bestDist = d
        bestId = id
      }
    }
  }
  return bestId
}

private fun sampleExtendedTrack(cells: List<GridCell>, slideOffset: Float, layout: BoardLayout): List<Offset> {
  val (dr, dc) = ArrowEngine.getDirection(cells)
  val tail = cells.last()
  val extCells = ArrayList<GridCell>(cells.size + layout.gridSize + 3).apply {
    addAll(cells)
    for (k in 1..layout.gridSize + 3) {
      add(GridCell(tail.r + dr * k, tail.c + dc * k))
    }
  }

  val totalArrowLen = (cells.size - 1).toFloat()
  val startDist = max(0f, slideOffset)
  val endDist = startDist + totalArrowLen
  val pts = mutableListOf<Offset>()

  for (i in 0 until extCells.size - 1) {
    val segStart = i.toFloat()
    val segEnd = (i + 1).toFloat()
    if (segEnd < startDist || segStart > endDist) continue

    val t0 = max(0f, startDist - segStart)
    val t1 = min(1f, endDist - segStart)
    val pA = extCells[i]
    val pB = extCells[i + 1]

    val r0 = pA.r + (pB.r - pA.r) * t0
    val c0 = pA.c + (pB.c - pA.c) * t0
    val r1 = pA.r + (pB.r - pA.r) * t1
    val c1 = pA.c + (pB.c - pA.c) * t1

    if (pts.isEmpty()) pts.add(gridToPixel(r0, c0, layout))
    pts.add(gridToPixel(r1, c1, layout))
  }
  return pts
}

private fun DrawScope.drawArrowPolyline(
  pts: List<Offset>,
  lineWidth: Float,
  color: Color,
  layout: BoardLayout,
  glowColor: Color? = null,
) {
  if (pts.size < 2) return
  val radius = min(layout.stepPx * 0.34f, lineWidth * 1.9f)
  val shaftPath = Path()
  shaftPath.moveTo(pts[0].x, pts[0].y)

  for (i in 1 until pts.size - 1) {
    val prev = pts[i - 1]
    val curr = pts[i]
    val next = pts[i + 1]
    val v1x = curr.x - prev.x
    val v1y = curr.y - prev.y
    val len1 = hypot(v1x, v1y)
    val v2x = next.x - curr.x
    val v2y = next.y - curr.y
    val len2 = hypot(v2x, v2y)

    if (len1 > 0.5f && len2 > 0.5f) {
      val r = min(radius, min(len1 * 0.45f, len2 * 0.45f))
      val bx = curr.x - (v1x / len1) * r
      val by = curr.y - (v1y / len1) * r
      val ax = curr.x + (v2x / len2) * r
      val ay = curr.y + (v2y / len2) * r
      shaftPath.lineTo(bx, by)
      shaftPath.quadraticTo(curr.x, curr.y, ax, ay)
    } else {
      shaftPath.lineTo(curr.x, curr.y)
    }
  }

  val last = pts[pts.lastIndex]
  val prev = pts[pts.lastIndex - 1]
  val dx = last.x - prev.x
  val dy = last.y - prev.y
  val segLen = hypot(dx, dy).coerceAtLeast(1f)
  val ux = dx / segLen
  val uy = dy / segLen
  val headLen = max(26f, lineWidth * 2.85f)
  val headWidth = max(18f, lineWidth * 1.9f)

  // Terminate shaft cleanly inside the arrowhead notch so StrokeCap.Round never bulges out
  val tipX = last.x + ux * (headLen * 0.28f)
  val tipY = last.y + uy * (headLen * 0.28f)
  val baseX = tipX - ux * headLen
  val baseY = tipY - uy * headLen
  val notchX = baseX + ux * (headLen * 0.30f)
  val notchY = baseY + uy * (headLen * 0.30f)
  val perpX = -uy
  val perpY = ux

  val shaftBack = min(headLen * 0.48f, segLen * 0.55f)
  val shaftEndX = last.x - ux * shaftBack
  val shaftEndY = last.y - uy * shaftBack
  shaftPath.lineTo(shaftEndX, shaftEndY)

  val headPath = Path().apply {
    moveTo(tipX, tipY)
    lineTo(baseX + perpX * headWidth, baseY + perpY * headWidth)
    lineTo(notchX, notchY)
    lineTo(baseX - perpX * headWidth, baseY - perpY * headWidth)
    close()
  }

  if (glowColor != null) {
    drawPath(
      path = shaftPath,
      color = glowColor,
      style = Stroke(width = lineWidth * 2.1f, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
    drawCircle(color = glowColor, radius = lineWidth * 1.15f, center = pts[0])
    drawPath(path = headPath, color = glowColor, style = Stroke(width = lineWidth * 0.9f, join = StrokeJoin.Round))
  }

  drawPath(
    path = shaftPath,
    color = color,
    style = Stroke(width = lineWidth, cap = StrokeCap.Round, join = StrokeJoin.Round),
  )
  drawCircle(color = color, radius = lineWidth * 0.62f, center = pts[0])
  drawPath(path = headPath, color = color)
}
