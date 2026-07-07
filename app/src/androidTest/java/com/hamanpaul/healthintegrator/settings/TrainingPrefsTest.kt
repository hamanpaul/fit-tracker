package com.hamanpaul.healthintegrator.settings

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.hamanpaul.healthintegrator.training.session.Locations
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TrainingPrefsTest {
    private val prefs = TrainingPrefs(ApplicationProvider.getApplicationContext())

    @Test fun bodyweight_and_met_defaults_then_set() = runBlocking {
        assertEquals(5.0, prefs.met(), 0.0)
        prefs.setBodyweightKg(80.0); assertEquals(80.0, prefs.bodyweightKg(), 0.0)
        prefs.setMet(6.0); assertEquals(6.0, prefs.met(), 0.0)
    }

    @Test fun locations_default_then_add() = runBlocking {
        assertTrue(prefs.locations().containsAll(Locations.DEFAULTS))
        prefs.setLocations(Locations.add(prefs.locations(), "公園"))
        assertTrue(prefs.locations().contains("公園"))
    }

    @Test fun exercise_library_version_round_trip() = runBlocking {
        prefs.setExerciseLibraryVersion(2)
        assertEquals(2, prefs.exerciseLibraryVersion())
    }
}
