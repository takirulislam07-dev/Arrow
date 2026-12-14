package com.example.game

import kotlin.math.abs
import kotlin.math.min
import kotlin.random.Random
import org.json.JSONArray
import org.json.JSONObject

data class GridCell(val r: Int, val c: Int)

data class ArrowEntity(
  val id: Int,
  val cells: List<GridCell>,
)

data class ArrowLevel(
  val id: String,
  val name: String,
  val difficulty: String,
  val size: Int,
  val arrows: List<List<GridCell>>,
  val isProcedural: Boolean = false,
)

data class LevelStats(
  val bestMs: Long,
  val bestMoves: Int,
  val solved: Boolean,
)

data class RayCheckResult(
  val clear: Boolean,
  val blockerId: Int? = null,
  val dist: Int = 0,
  val selfBlocked: Boolean = false,
)

data class SolveResult(
  val solvable: Boolean,
  val deadlockedIds: List<Int>,
  val order: List<Int>,
)

object ArrowEngine {

  val HANDCRAFTED_LEVELS: List<ArrowLevel> = listOf(
    ArrowLevel(
      id = "c1", name = "First Steps", difficulty = "Tutorial", size = 5,
      arrows = pts(
        listOf(1 to 0, 1 to 1, 1 to 2),
        listOf(3 to 3, 2 to 3, 1 to 3),
        listOf(3 to 1, 3 to 2),
        listOf(4 to 2, 4 to 1, 4 to 0),
      )
    ),
    ArrowLevel(
      id = "c2", name = "Crossroads", difficulty = "Easy", size = 6,
      arrows = pts(
        listOf(1 to 1, 1 to 2, 1 to 3),
        listOf(3 to 4, 2 to 4, 1 to 4),
        listOf(0 to 4, 0 to 3, 0 to 2),
        listOf(4 to 1, 3 to 1, 2 to 1),
        listOf(4 to 3, 4 to 2),
        listOf(5 to 1, 5 to 2, 5 to 3, 5 to 4),
      )
    ),
    ArrowLevel(
      id = "c3", name = "Pinwheel", difficulty = "Easy", size = 6,
      arrows = pts(
        listOf(0 to 1, 0 to 2, 1 to 2),
        listOf(1 to 4, 2 to 4, 2 to 3),
        listOf(4 to 4, 4 to 3, 3 to 3),
        listOf(3 to 1, 2 to 1),
        listOf(5 to 2, 4 to 2, 4 to 1, 4 to 0),
        listOf(0 to 5, 1 to 5, 2 to 5, 3 to 5),
      )
    ),
    ArrowLevel(
      id = "c4", name = "Corner Lock", difficulty = "Easy", size = 7,
      arrows = pts(
        listOf(1 to 1, 1 to 2, 1 to 3, 2 to 3),
        listOf(0 to 5, 0 to 4, 0 to 3, 0 to 2),
        listOf(3 to 5, 2 to 5, 1 to 5),
        listOf(5 to 4, 4 to 4, 3 to 4),
        listOf(4 to 1, 4 to 2, 4 to 3),
        listOf(2 to 1, 3 to 1, 3 to 2),
        listOf(6 to 1, 6 to 2, 6 to 3, 6 to 4, 6 to 5),
      )
    ),
    ArrowLevel(
      id = "c5", name = "Zig-Zag Alley", difficulty = "Medium", size = 7,
      arrows = pts(
        listOf(2 to 4, 3 to 4, 3 to 3),
        listOf(3 to 2, 4 to 2, 4 to 1, 3 to 1, 3 to 0),
        listOf(6 to 4, 6 to 3, 5 to 3, 5 to 4),
        listOf(4 to 4, 4 to 5, 5 to 5, 5 to 6, 4 to 6, 3 to 6),
        listOf(3 to 5, 2 to 5, 2 to 6),
        listOf(1 to 6, 0 to 6, 0 to 5, 1 to 5, 1 to 4, 1 to 3),
        listOf(2 to 3, 2 to 2, 1 to 2, 1 to 1),
        listOf(5 to 0, 6 to 0, 6 to 1, 5 to 1, 5 to 2, 6 to 2),
        listOf(0 to 4, 0 to 3, 0 to 2, 0 to 1, 0 to 0),
      )
    ),
    ArrowLevel(
      id = "c6", name = "Twin Spirals", difficulty = "Medium", size = 8,
      arrows = pts(
        listOf(2 to 4, 1 to 4, 1 to 5, 2 to 5, 2 to 6),
        listOf(1 to 7, 2 to 7, 3 to 7),
        listOf(4 to 6, 4 to 7, 5 to 7, 6 to 7),
        listOf(7 to 6, 7 to 7),
        listOf(4 to 1, 5 to 1, 5 to 2, 6 to 2, 6 to 1),
        listOf(6 to 0, 7 to 0, 7 to 1, 7 to 2, 7 to 3, 6 to 3),
        listOf(5 to 3, 5 to 4, 4 to 4, 3 to 4, 3 to 3),
        listOf(1 to 2, 2 to 2, 2 to 3, 1 to 3),
        listOf(4 to 3, 4 to 2, 3 to 2, 3 to 1, 2 to 1),
        listOf(0 to 6, 0 to 5, 0 to 4, 0 to 3),
      )
    ),
    ArrowLevel(
      id = "c7", name = "Traffic Jam", difficulty = "Medium", size = 8,
      arrows = pts(
        listOf(1 to 0, 1 to 1, 1 to 2),
        listOf(3 to 3, 2 to 3, 1 to 3, 1 to 4),
        listOf(2 to 5, 1 to 5),
        listOf(0 to 6, 1 to 6, 2 to 6, 3 to 6),
        listOf(4 to 1, 3 to 1, 2 to 1, 2 to 2),
        listOf(4 to 2, 4 to 3, 4 to 4, 4 to 5),
        listOf(6 to 5, 5 to 5, 5 to 4),
        listOf(6 to 2, 5 to 2, 5 to 1),
        listOf(7 to 1, 7 to 2, 7 to 3, 7 to 4),
        listOf(6 to 6, 6 to 7),
      )
    ),
    ArrowLevel(
      id = "c8", name = "Serpentine", difficulty = "Medium", size = 8,
      arrows = pts(
        listOf(0 to 2, 1 to 2, 1 to 3, 0 to 3, 0 to 4),
        listOf(2 to 5, 1 to 5, 1 to 4),
        listOf(3 to 1, 2 to 1, 1 to 1, 1 to 0),
        listOf(3 to 2, 3 to 3, 3 to 4, 2 to 4),
        listOf(4 to 6, 3 to 6, 2 to 6),
        listOf(5 to 2, 4 to 2, 4 to 3, 4 to 4),
        listOf(6 to 4, 5 to 4, 5 to 5, 5 to 6),
        listOf(6 to 1, 6 to 2, 6 to 3),
        listOf(7 to 5, 7 to 4, 7 to 3, 7 to 2),
        listOf(0 to 6, 0 to 7),
      )
    ),
    ArrowLevel(
      id = "c9", name = "Labyrinth", difficulty = "Hard", size = 9,
      arrows = pts(
        listOf(1 to 1, 1 to 2, 2 to 2, 2 to 3, 1 to 3),
        listOf(0 to 5, 0 to 4, 0 to 3, 0 to 2),
        listOf(3 to 4, 2 to 4, 1 to 4, 1 to 5),
        listOf(4 to 6, 3 to 6, 2 to 6, 1 to 6),
        listOf(4 to 1, 3 to 1, 2 to 1),
        listOf(5 to 2, 4 to 2, 4 to 3, 3 to 3),
        listOf(6 to 4, 5 to 4, 4 to 4, 4 to 5),
        listOf(6 to 1, 6 to 2, 6 to 3),
        listOf(7 to 6, 6 to 6, 5 to 6, 5 to 7),
        listOf(7 to 2, 7 to 3, 7 to 4, 7 to 5),
        listOf(8 to 1, 8 to 2, 8 to 3, 8 to 4, 8 to 5),
        listOf(1 to 7, 2 to 7, 3 to 7, 4 to 7),
      )
    ),
    ArrowLevel(
      id = "c10", name = "Double Helix", difficulty = "Hard", size = 9,
      arrows = pts(
        listOf(1 to 8, 1 to 7, 0 to 7, 0 to 8),
        listOf(0 to 4, 0 to 3, 0 to 2, 1 to 2, 1 to 3, 2 to 3),
        listOf(8 to 3, 7 to 3, 7 to 2, 8 to 2, 8 to 1),
        listOf(5 to 0, 5 to 1, 4 to 1, 4 to 2, 3 to 2, 3 to 3),
        listOf(3 to 5, 3 to 6, 2 to 6),
        listOf(2 to 5, 2 to 4, 3 to 4),
        listOf(4 to 4, 4 to 3, 5 to 3, 6 to 3, 6 to 4),
        listOf(5 to 5, 6 to 5, 7 to 5, 7 to 4, 8 to 4, 8 to 5),
        listOf(7 to 8, 7 to 7, 6 to 7, 6 to 6, 7 to 6, 8 to 6),
        listOf(6 to 2, 6 to 1, 7 to 1, 7 to 0, 8 to 0),
        listOf(8 to 7, 8 to 8),
        listOf(4 to 0, 3 to 0, 3 to 1, 2 to 1, 2 to 0, 1 to 0),
        listOf(2 to 8, 2 to 7, 3 to 7, 3 to 8),
      )
    ),
    ArrowLevel(
      id = "c11", name = "Grand Matrix", difficulty = "Expert", size = 10,
      arrows = pts(
        listOf(0 to 7, 1 to 7, 1 to 6, 0 to 6),
        listOf(8 to 5, 8 to 4, 7 to 4),
        listOf(6 to 6, 6 to 5, 5 to 5, 5 to 4),
        listOf(6 to 3, 5 to 3, 4 to 3, 4 to 4),
        listOf(4 to 6, 3 to 6, 3 to 7, 4 to 7, 4 to 8),
        listOf(4 to 5, 3 to 5, 3 to 4, 2 to 4),
        listOf(2 to 5, 1 to 5, 1 to 4),
        listOf(0 to 5, 0 to 4, 0 to 3),
        listOf(5 to 8, 5 to 9, 4 to 9),
        listOf(0 to 2, 1 to 2, 1 to 1),
        listOf(3 to 2, 3 to 1, 4 to 1, 4 to 2, 5 to 2),
        listOf(3 to 3, 2 to 3, 2 to 2, 2 to 1, 2 to 0, 1 to 0),
        listOf(8 to 3, 9 to 3, 9 to 2, 8 to 2, 8 to 1),
        listOf(1 to 9, 1 to 8, 0 to 8),
        listOf(3 to 9, 3 to 8, 2 to 8, 2 to 9),
      )
    ),
    ArrowLevel(
      id = "c12", name = "Master Knot", difficulty = "Expert", size = 10,
      arrows = pts(
        listOf(8 to 0, 9 to 0, 9 to 1, 8 to 1, 8 to 2),
        listOf(8 to 4, 8 to 3, 9 to 3, 9 to 4),
        listOf(9 to 5, 8 to 5, 8 to 6),
        listOf(9 to 8, 8 to 8, 8 to 7, 7 to 7, 6 to 7, 6 to 6),
        listOf(6 to 1, 6 to 0, 5 to 0, 5 to 1),
        listOf(7 to 1, 7 to 2, 6 to 2, 5 to 2),
        listOf(7 to 8, 7 to 9, 8 to 9),
        listOf(4 to 6, 4 to 7, 5 to 7, 5 to 8, 4 to 8, 4 to 9),
        listOf(7 to 4, 6 to 4, 5 to 4),
        listOf(5 to 3, 4 to 3, 4 to 2, 3 to 2, 3 to 3, 2 to 3),
        listOf(2 to 2, 1 to 2, 1 to 3),
        listOf(4 to 5, 4 to 4, 3 to 4, 3 to 5, 2 to 5, 2 to 6),
        listOf(0 to 5, 1 to 5, 1 to 4, 0 to 4),
        listOf(3 to 8, 2 to 8, 2 to 9, 1 to 9),
        listOf(0 to 3, 0 to 2, 0 to 1),
        listOf(2 to 7, 1 to 7, 1 to 6, 0 to 6, 0 to 7),
        listOf(1 to 8, 0 to 8, 0 to 9),
      )
    ),
  )

  private fun pts(vararg paths: List<Pair<Int, Int>>): List<List<GridCell>> =
    paths.map { path -> path.map { (r, c) -> GridCell(r, c) } }

  fun getDirection(cells: List<GridCell>): Pair<Int, Int> {
    val a = cells[cells.size - 2]
    val b = cells[cells.size - 1]
    return (b.r - a.r) to (b.c - a.c)
  }

  fun checkArrowRay(arrow: ArrowEntity, arrows: List<ArrowEntity>, gridSize: Int): RayCheckResult {
    val (dr, dc) = getDirection(arrow.cells)
    val head = arrow.cells.last()
    val occ = HashMap<GridCell, Int>(arrows.size * 4)
    for (a in arrows) {
      for (cell in a.cells) occ[cell] = a.id
    }
    var step = 1
    var r = head.r + dr
    var c = head.c + dc
    while (r in 0 until gridSize && c in 0 until gridSize) {
      val hitId = occ[GridCell(r, c)]
      if (hitId != null) {
        return RayCheckResult(
          clear = false,
          blockerId = hitId,
          dist = step,
          selfBlocked = hitId == arrow.id,
        )
      }
      r += dr
      c += dc
      step++
    }
    return RayCheckResult(clear = true, dist = step)
  }

  fun solveBoard(rawArrows: List<List<GridCell>>, gridSize: Int): SolveResult {
    val remaining = rawArrows.mapIndexed { idx, cells -> ArrowEntity(idx, cells) }.toMutableList()
    val order = mutableListOf<Int>()
    var changed = true
    while (remaining.isNotEmpty() && changed) {
      changed = false
      for (i in remaining.indices) {
        val candidate = remaining[i]
        if (checkArrowRay(candidate, remaining, gridSize).clear) {
          order.add(candidate.id)
          remaining.removeAt(i)
          changed = true
          break
        }
      }
    }
    return SolveResult(
      solvable = remaining.isEmpty(),
      deadlockedIds = remaining.map { it.id },
      order = order,
    )
  }

  fun generateProceduralLevel(gridSize: Int, diffLabel: String): ArrowLevel {
    val targetCount = when (gridSize) {
      6 -> 7
      8 -> 11
      else -> 16
    }
    val dirs = listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1)
    val rng = Random(System.currentTimeMillis())

    repeat(28) {
      val placed = mutableListOf<List<GridCell>>()
      val occupied = HashSet<GridCell>()

      fun inBounds(r: Int, c: Int) = r in 0 until gridSize && c in 0 until gridSize

      fun rayClearOfPlacedAndSelf(cells: List<GridCell>): Boolean {
        val selfSet = cells.toHashSet()
        val (dr, dc) = getDirection(cells)
        val head = cells.last()
        var r = head.r + dr
        var c = head.c + dc
        while (inBounds(r, c)) {
          val cell = GridCell(r, c)
          if (cell in occupied || cell in selfSet) return false
          r += dr
          c += dc
        }
        return true
      }

      fun countBlockedPlacedRays(cells: List<GridCell>): Int {
        val candSet = cells.toHashSet()
        var blocks = 0
        for (prev in placed) {
          val (dr, dc) = getDirection(prev)
          val head = prev.last()
          var r = head.r + dr
          var c = head.c + dc
          while (inBounds(r, c)) {
            if (GridCell(r, c) in candSet) {
              blocks++
              break
            }
            r += dr
            c += dc
          }
        }
        return blocks
      }

      var slot = 0
      while (slot < targetCount * 4 && placed.size < targetCount) {
        slot++
        val desiredLen = 2 + rng.nextInt(if (gridSize >= 8) 4 else 3)
        var bestCand: List<GridCell>? = null
        var bestScore = -1.0

        repeat(30) {
          val sr = rng.nextInt(gridSize)
          val sc = rng.nextInt(gridSize)
          val start = GridCell(sr, sc)
          if (start in occupied) return@repeat

          val path = mutableListOf(start)
          val pathSet = hashSetOf(start)
          var curDir = dirs[rng.nextInt(4)]

          for (step in 1 until desiredLen) {
            val cur = path.last()
            val candidates = mutableListOf<Pair<GridCell, Pair<Int, Int>>>()
            for (d in dirs) {
              val nr = cur.r + d.first
              val nc = cur.c + d.second
              val next = GridCell(nr, nc)
              if (inBounds(nr, nc) && next !in occupied && next !in pathSet) {
                val weight = if (d == curDir) 3 else 2
                repeat(weight) { candidates.add(next to d) }
              }
            }
            if (candidates.isEmpty()) break
            val pick = candidates[rng.nextInt(candidates.size)]
            path.add(pick.first)
            pathSet.add(pick.first)
            curDir = pick.second
          }

          if (path.size < 2 || !rayClearOfPlacedAndSelf(path)) return@repeat

          val blocks = countBlockedPlacedRays(path)
          val bends = countBends(path)
          val score = blocks * 4.0 + min(bends, 2) * 2.0 + path.size * 0.4 + rng.nextDouble()
          if (score > bestScore) {
            bestScore = score
            bestCand = path
          }
        }

        if (bestCand != null) {
          placed.add(bestCand!!)
          occupied.addAll(bestCand!!)
        }
      }

      if (placed.size >= maxOf(5, targetCount - 2)) {
        if (solveBoard(placed, gridSize).solvable) {
          return ArrowLevel(
            id = "proc_${gridSize}_${System.currentTimeMillis()}",
            name = "$diffLabel ${gridSize}×${gridSize}",
            difficulty = diffLabel,
            size = gridSize,
            arrows = placed,
            isProcedural = true,
          )
        }
      }
    }

    val fallback = (0 until gridSize - 1).map { r ->
      listOf(GridCell(r, 0), GridCell(r, 1), GridCell(r, 2))
    }
    return ArrowLevel(
      id = "proc_${gridSize}_${System.currentTimeMillis()}",
      name = "$diffLabel ${gridSize}×${gridSize}",
      difficulty = diffLabel,
      size = gridSize,
      arrows = fallback,
      isProcedural = true,
    )
  }

  private fun countBends(cells: List<GridCell>): Int {
    var bends = 0
    for (i in 2 until cells.size) {
      val dr1 = cells[i - 1].r - cells[i - 2].r
      val dc1 = cells[i - 1].c - cells[i - 2].c
      val dr2 = cells[i].r - cells[i - 1].r
      val dc2 = cells[i].c - cells[i - 1].c
      if (dr1 != dr2 || dc1 != dc2) bends++
    }
    return bends
  }

  fun levelToJson(level: ArrowLevel): String {
    val root = JSONObject()
    root.put("id", level.id)
    root.put("name", level.name)
    root.put("difficulty", level.difficulty)
    root.put("size", level.size)
    val arrowsArr = JSONArray()
    for (arr in level.arrows) {
      val pathArr = JSONArray()
      for (cell in arr) {
        val pt = JSONArray()
        pt.put(cell.r)
        pt.put(cell.c)
        pathArr.put(pt)
      }
      arrowsArr.put(pathArr)
    }
    root.put("arrows", arrowsArr)
    return root.toString(2)
  }

  fun parseLevelJson(rawText: String): Result<ArrowLevel> {
    return runCatching {
      val obj = JSONObject(rawText)
      val size = obj.getInt("size")
      require(size in 5..12) { "Grid size must be between 5 and 12." }
      val arrowsJson = obj.getJSONArray("arrows")
      require(arrowsJson.length() > 0) { "JSON must contain a non-empty \"arrows\" array." }

      val seen = HashSet<GridCell>()
      val parsedArrows = mutableListOf<List<GridCell>>()

      for (i in 0 until arrowsJson.length()) {
        val pathJson = arrowsJson.getJSONArray(i)
        require(pathJson.length() >= 2) { "Each arrow needs at least 2 grid points." }
        val path = mutableListOf<GridCell>()
        for (j in 0 until pathJson.length()) {
          val pt = pathJson.getJSONArray(j)
          val r = pt.getInt(0)
          val c = pt.getInt(1)
          require(r in 0 until size && c in 0 until size) {
            "Point [$r,$c] is out of bounds for ${size}×${size}."
          }
          val cell = GridCell(r, c)
          require(seen.add(cell)) { "Overlapping cell at [$r,$c]." }
          if (j > 0) {
            val prev = path.last()
            require(abs(r - prev.r) + abs(c - prev.c) == 1) {
              "Arrow segments must be orthogonally adjacent."
            }
          }
          path.add(cell)
        }
        parsedArrows.add(path)
      }

      val name = obj.optString("name", "Imported Level").trim().ifEmpty { "Imported Level" }
      val id = obj.optString("id", "custom_${System.currentTimeMillis()}")
      val diff = obj.optString("difficulty", "Custom")
      ArrowLevel(id = id, name = name, difficulty = diff, size = size, arrows = parsedArrows)
    }
  }
}
