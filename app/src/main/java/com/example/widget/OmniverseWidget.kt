package com.example.widget

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.glance.Button
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.example.data.AppDatabase
import com.example.data.TrackedItem

class OmniverseWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val db = AppDatabase.getDatabase(context)
        val dao = db.trackedItemDao()
        
        var items = emptyList<TrackedItem>()
        try {
            items = dao.getTopPinnedItems()
        } catch (e: Exception) {
            // Ignore in prototype preview
        }

        provideContent {
            // High-fidelity dark widget layout
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(ColorProvider(Color(0xFF0C101B)))
                    .padding(12.dp),
                verticalAlignment = Alignment.Top,
                horizontalAlignment = Alignment.Start
            ) {
                Text(
                    text = "OMNIVERSE MAIN PINNED",
                    style = TextStyle(
                        color = ColorProvider(Color(0xFF00ADB5)),
                        fontWeight = FontWeight.Bold
                    )
                )
                Spacer(modifier = GlanceModifier.height(8.dp))

                if (items.isEmpty()) {
                    Text(
                        text = "No pinned streams found in core.",
                        style = TextStyle(color = ColorProvider(Color(0xFF6B7280)))
                    )
                } else {
                    for (item in items) {
                        val itemIdParam = actionParametersOf(ItemIdKey to item.id)
                        Row(
                            modifier = GlanceModifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = GlanceModifier.defaultWeight()) {
                                Text(
                                    text = item.title,
                                    style = TextStyle(
                                        color = ColorProvider(Color(0xFFEEEEEE)),
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                                Text(
                                    text = "Milestone: ${item.currentMilestone}",
                                    style = TextStyle(color = ColorProvider(Color(0xFFFFD369)))
                                )
                            }
                            Spacer(modifier = GlanceModifier.width(8.dp))
                            Button(
                                text = "+1",
                                onClick = actionRunCallback<AdvanceWidgetAction>(itemIdParam),
                                modifier = GlanceModifier.width(48.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    companion object {
        val ItemIdKey = ActionParameters.Key<String>("item_id")
    }
}

class AdvanceWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val itemId = parameters[OmniverseWidget.ItemIdKey] ?: return
        val db = AppDatabase.getDatabase(context)
        val dao = db.trackedItemDao()
        val item = dao.getItemById(itemId)
        if (item != null) {
            val updated = item.copy(currentMilestone = item.currentMilestone + 1)
            dao.updateItem(updated)
            
            // Clean increase EXP as well
            val profileDao = db.userProfileDao()
            val currentProfile = profileDao.getUserProfile() ?: com.example.data.UserProfile()
            val newExp = currentProfile.totalExp + 15
            profileDao.insertProfile(
                currentProfile.copy(
                    totalExp = newExp,
                    userTitle = com.example.data.UserProfile.getTierForExp(newExp)
                )
            )

            // Force widget refresh
            OmniverseWidget().update(context, glanceId)
        }
    }
}
