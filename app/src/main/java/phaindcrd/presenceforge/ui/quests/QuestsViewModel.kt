package phaindcrd.presenceforge.ui.quests

import android.content.Context
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import phaindcrd.presenceforge.data.db.*
import phaindcrd.presenceforge.service.ActiveQuestTimer
import phaindcrd.presenceforge.service.QuestTimerService
import phaindcrd.presenceforge.worker.QuestExpiryWorker
import javax.inject.Inject

@HiltViewModel
class QuestsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val questDao: QuestDao,
    private val orbsDao: OrbsDao,
    private val wishlistDao: WishlistDao
) : ViewModel() {
    val quests: StateFlow<List<QuestEntity>> = questDao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val orbsEntries: StateFlow<List<OrbsEntryEntity>> = orbsDao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val wishlist: StateFlow<List<WishlistItemEntity>> = wishlistDao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val activeTimer: StateFlow<ActiveQuestTimer> = QuestTimerService.timer

    init { QuestExpiryWorker.schedule(context) }

    fun addQuest(title: String, game: String, type: QuestType, min: Int, reward: String, orbs: Int, days: Int, notes: String) {
        if (title.isBlank()) return
        val now = System.currentTimeMillis()
        viewModelScope.launch {
            questDao.upsert(QuestEntity(title = title.trim(), game = game.trim(), type = type.name, requiredMin = min.coerceAtLeast(1), reward = reward.trim(), rewardOrbs = orbs.coerceAtLeast(0), startAt = now, expireAt = now + days.coerceAtLeast(1) * 86_400_000L, notes = notes.trim()))
        }
    }

    fun cycleStatus(q: QuestEntity) {
        val next = runCatching { QuestStatus.valueOf(q.status) }.getOrDefault(QuestStatus.TODO).next()
        viewModelScope.launch {
            questDao.updateStatus(q.id, next.name)
            if (next == QuestStatus.CLAIMED && q.rewardOrbs > 0) orbsDao.insert(OrbsEntryEntity(note = "Claimed: ${q.title}", deltaOrbs = q.rewardOrbs))
        }
    }

    fun deleteQuest(id: Long) = viewModelScope.launch {
        if (QuestTimerService.timer.value.questId == id) {
            QuestTimerService.stop(context)
        }
        questDao.deleteById(id)
    }

    fun startTimer(id: Long) = QuestTimerService.start(context, id)
    fun toggleTimerPause() = QuestTimerService.togglePause(context)
    fun stopTimer() = QuestTimerService.stop(context)
    fun addOrbsEntry(note: String, delta: Int) { if (delta != 0) viewModelScope.launch { orbsDao.insert(OrbsEntryEntity(note = note.trim().ifEmpty { "Orbs" }, deltaOrbs = delta)) } }
    fun deleteOrbsEntry(id: Long) = viewModelScope.launch { orbsDao.deleteById(id) }
    fun addWishlistItem(name: String, cost: Int) { if (name.isNotBlank() && cost > 0) viewModelScope.launch { wishlistDao.upsert(WishlistItemEntity(name = name.trim(), costOrbs = cost)) } }
    fun deleteWishlistItem(id: Long) = viewModelScope.launch { wishlistDao.deleteById(id) }
    fun openDiscordApp(): Boolean = runCatching {
        val intent = context.packageManager.getLaunchIntentForPackage("com.discord") ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        true
    }.getOrDefault(false)
}
