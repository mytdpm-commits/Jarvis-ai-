package com.example.memory

import com.example.security.SecureStorage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Repository mediating between Room, Keystore encryption for sensitive memories, and ViewModels.
 */
class MemoryRepository(
    private val dao: JarvisDao,
    private val secureStorage: SecureStorage
) {
    val memories: Flow<List<MemoryEntry>> = dao.observeMemories().map { list ->
        list.map { decryptIfNeeded(it) }
    }

    val conversations: Flow<List<Conversation>> = dao.observeConversations()
    val recentActions: Flow<List<ActionLog>> = dao.observeRecentActions()
    val reminders: Flow<List<ReminderItem>> = dao.observeReminders()

    fun observeMessages(conversationId: Long): Flow<List<ChatMessage>> =
        dao.observeMessages(conversationId)

    suspend fun getMessagesOnce(conversationId: Long): List<ChatMessage> =
        dao.getMessagesOnce(conversationId)

    suspend fun saveMemory(
        title: String,
        content: String,
        category: MemoryCategory = MemoryCategory.FACT,
        sensitive: Boolean = false
    ): Long {
        if (containsLikelySecret(content)) {
            throw IllegalArgumentException(
                "For your security, passwords, payment details, and API secrets cannot be stored in AI memory."
            )
        }
        val storedContent = if (sensitive) secureStorage.encrypt(content.trim()) else content.trim()
        val entry = MemoryEntry(
            title = title.trim().ifEmpty { content.take(40).trim() },
            content = storedContent,
            category = category.name,
            isSensitiveEncrypted = sensitive && storedContent.isNotEmpty()
        )
        return dao.insertMemory(entry)
    }

    suspend fun updateMemory(entry: MemoryEntry, newTitle: String, newContent: String, newCategory: MemoryCategory, sensitive: Boolean) {
        if (containsLikelySecret(newContent)) {
            throw IllegalArgumentException(
                "For your security, passwords, payment details, and API secrets cannot be stored in AI memory."
            )
        }
        val storedContent = if (sensitive) secureStorage.encrypt(newContent.trim()) else newContent.trim()
        dao.updateMemory(
            entry.copy(
                title = newTitle.trim().ifEmpty { newContent.take(40).trim() },
                content = storedContent,
                category = newCategory.name,
                isSensitiveEncrypted = sensitive && storedContent.isNotEmpty(),
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteMemory(entry: MemoryEntry) = dao.deleteMemory(entry)

    suspend fun deleteMemoryByKeyword(keyword: String): Int {
        val needle = keyword.trim().lowercase()
        if (needle.isEmpty()) return 0
        val all = dao.getAllMemoriesOnce().map { decryptIfNeeded(it) }
        val matches = all.filter {
            it.title.lowercase().contains(needle) || it.content.lowercase().contains(needle)
        }
        matches.forEach { dao.deleteMemory(it) }
        return matches.size
    }

    suspend fun clearAllMemories() = dao.clearAllMemories()

    /**
     * Retrieves the most relevant saved memories for injecting into Gemini system context.
     */
    suspend fun retrieveRelevantMemories(query: String, limit: Int = 10): List<MemoryEntry> {
        val all = dao.getAllMemoriesOnce().map { decryptIfNeeded(it) }
        if (all.isEmpty()) return emptyList()
        val tokens = query.lowercase()
            .split(Regex("[^\\p{L}\\p{N}]+"))
            .filter { it.length >= 3 }
            .toSet()

        return all.sortedByDescending { entry ->
            var score = 0
            if (entry.category == MemoryCategory.PREFERENCE.name ||
                entry.category == MemoryCategory.LANGUAGE.name
            ) {
                score += 5
            }
            val hay = (entry.title + " " + entry.content).lowercase()
            tokens.forEach { token ->
                if (hay.contains(token)) score += 4
            }
            score
        }.take(limit)
    }

    suspend fun createConversation(title: String = "New Session"): Long =
        dao.insertConversation(Conversation(title = title))

    suspend fun updateConversationMeta(id: Long, title: String) =
        dao.updateConversationMeta(id, title, System.currentTimeMillis())

    suspend fun deleteConversation(id: Long) = dao.deleteConversationById(id)

    suspend fun insertMessage(
        conversationId: Long,
        role: String,
        content: String,
        languageCode: String = "en",
        actionSummary: String? = null,
        hasImage: Boolean = false
    ): Long = dao.insertMessage(
        ChatMessage(
            conversationId = conversationId,
            role = role,
            content = content,
            languageCode = languageCode,
            actionSummary = actionSummary,
            hasImage = hasImage
        )
    )

    suspend fun logAction(actionType: String, description: String, status: String) {
        dao.insertActionLog(
            ActionLog(
                actionType = actionType,
                description = description,
                status = status
            )
        )
    }

    suspend fun addReminder(title: String, timeLabel: String): Long =
        dao.insertReminder(ReminderItem(title = title.trim(), timeLabel = timeLabel.trim()))

    suspend fun toggleReminder(id: Long, isDone: Boolean) = dao.toggleReminder(id, isDone)
    suspend fun deleteReminder(id: Long) = dao.deleteReminder(id)

    suspend fun clearAllUserData() {
        dao.clearAllMemories()
        dao.clearAllConversations()
        dao.clearActionLogs()
        dao.clearAllReminders()
        secureStorage.clearAllSecrets()
    }

    private fun decryptIfNeeded(entry: MemoryEntry): MemoryEntry {
        return if (entry.isSensitiveEncrypted) {
            entry.copy(content = secureStorage.decrypt(entry.content))
        } else entry
    }

    private fun containsLikelySecret(text: String): Boolean {
        val lower = text.lowercase()
        val blocked = listOf(
            "password is", "my password", "pin is", "cvv", "credit card",
            "sk_", "xi-api-key", "aizasyd", "api key is", "secret key is"
        )
        return blocked.any { lower.contains(it) }
    }
}
