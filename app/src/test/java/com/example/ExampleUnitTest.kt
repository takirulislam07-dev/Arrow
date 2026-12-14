package com.example

import com.example.game.ArrowEngine
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
  @Test
  fun allHandcraftedLevelsAreValidAndSolvable() {
    for (lvl in ArrowEngine.HANDCRAFTED_LEVELS) {
      val result = ArrowEngine.solveBoard(lvl.arrows, lvl.size)
      assertTrue("Level ${lvl.id} should be solvable", result.solvable)
    }
  }

  @Test
  fun proceduralLevelsAreAlwaysSolvable() {
    for (size in listOf(6, 8, 10)) {
      val lvl = ArrowEngine.generateProceduralLevel(size, "Test")
      val result = ArrowEngine.solveBoard(lvl.arrows, lvl.size)
      assertTrue("Procedural ${size}x${size} should be solvable", result.solvable)
    }
  }
}
