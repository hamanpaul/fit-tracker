package com.hamanpaul.healthintegrator

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hamanpaul.healthintegrator.ui.AppRoot
import com.hamanpaul.healthintegrator.ui.training.TrainingRoot

private enum class Section(val label: String) { BodyComp("體脂同步"), Training("重訓") }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(Modifier.fillMaxSize()) {
                    var section by remember { mutableStateOf(Section.BodyComp) }
                    BackHandler(enabled = section != Section.BodyComp) {
                        section = Section.BodyComp
                    }
                    Column(Modifier.fillMaxSize()) {
                        Row(
                            Modifier.fillMaxWidth().padding(8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Section.entries.forEach { s ->
                                Button(onClick = { section = s }, modifier = Modifier.weight(1f)) {
                                    Text(s.label)
                                }
                            }
                        }
                        Box(Modifier.fillMaxSize()) {
                            when (section) {
                                Section.BodyComp -> AppRoot()
                                Section.Training -> TrainingRoot()
                            }
                        }
                    }
                }
            }
        }
    }
}
