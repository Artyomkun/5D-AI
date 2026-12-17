package android.src.main

import android.annotation.SuppressLint
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import java.util.Calendar

class ChatListAdapter(
    private val onChatClick: (ChatSession) -> Unit,
    private val onNewChatClick: () -> Unit,
    private val onDeleteChat: (ChatSession) -> Unit
): RecyclerView.Adapter<RecyclerView.ViewHolder>() {
    private val sessions = mutableListOf<ChatSession>()
    private var selectedId: String? = null

    companion object {
        const val VIEW_TYPE_NEW_CHAT = 0
        const val VIEW_TYPE_CHAT_SESSION = 1
    }

    inner class NewChatViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        init {
            itemView.setOnClickListener { 
                onNewChatClick() 
            }
        }
    }

    inner class ChatSessionViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val chatTitle: TextView = view.findViewById(R.id.chatTitle)
        val chatLastMessage: TextView = view.findViewById(R.id.chatLastMessage)
        val chatTime: TextView = view.findViewById(R.id.chatTime)

        init {
            itemView.setOnClickListener {
                val pos = bindingAdapterPosition
                if (pos > 0 && pos - 1 < sessions.size) {
                    onChatClick(sessions[pos - 1])
                }
            }
            itemView.setOnLongClickListener {
                val pos = bindingAdapterPosition
                if (pos > 0 && pos - 1 < sessions.size) {
                    onDeleteChat(sessions[pos - 1])
                    true
                } else {
                    false
                }
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        return when (viewType) {
            VIEW_TYPE_NEW_CHAT -> NewChatViewHolder(
                LayoutInflater.from(parent.context).inflate(R.layout.item_new_chat, parent, false)
            )
            VIEW_TYPE_CHAT_SESSION -> ChatSessionViewHolder(
                LayoutInflater.from(parent.context).inflate(R.layout.item_chat_session, parent, false)
            )
            else -> throw IllegalArgumentException("Unknown view type: $viewType")
        }
    }

    override fun getItemViewType(position: Int): Int {
        return if (position == 0) VIEW_TYPE_NEW_CHAT else VIEW_TYPE_CHAT_SESSION
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        if (holder is ChatSessionViewHolder && position > 0) {
            val session = sessions[position - 1]
            holder.chatTitle.text = session.title
            holder.chatLastMessage.text = if (session.lastMessage.isEmpty()) "Нет сообщений" else session.lastMessage
            holder.chatTime.text = formatTime(session.timestamp)

            val isSelected = session.id == selectedId
            holder.itemView.setBackgroundColor(if (isSelected) 0xFF1F3A5F.toInt() else 0xFF1E1E1E.toInt())
            holder.chatTitle.setTextColor(if (isSelected) 0xFFFFFFFF.toInt() else 0xFFBBBBBB.toInt())
        }
    }

    override fun getItemCount(): Int = sessions.size + 1

    @SuppressLint("NotifyDataSetChanged")
    fun setSessions(newSessions: List<ChatSession>) {
        sessions.clear()
        sessions.addAll(newSessions)
        notifyDataSetChanged()
    }

    fun addSession(session: ChatSession) {
        sessions.add(0, session)
        notifyItemInserted(1)
    }

    fun updateSession(updated: ChatSession) {
        val index = sessions.indexOfFirst { it.id == updated.id }
        if (index >= 0) {
            sessions[index] = updated
            notifyItemChanged(index + 1)
        }
    }

    fun removeSession(id: String) {
        val index = sessions.indexOfFirst { it.id == id }
        if (index >= 0) {
            sessions.removeAt(index)
            notifyItemRemoved(index + 1)
        }
    }

    fun selectSession(id: String?) {
        val oldSelected = sessions.indexOfFirst { it.id == selectedId }
        selectedId = id
        val newSelected = sessions.indexOfFirst { it.id == selectedId }
        if (oldSelected >= 0) notifyItemChanged(oldSelected + 1)
        if (newSelected >= 0) notifyItemChanged(newSelected + 1)
    }

    private fun formatTime(timestamp: Long): String {
        val cal = Calendar.getInstance()
        cal.timeInMillis = timestamp
        return buildString {
        append(cal.get(Calendar.HOUR_OF_DAY))
        append(":")
        append(
            String.run {
                val format = format(
                    "%02d",
                    cal.get(Calendar.MINUTE)
                )
                format
            }
        )
    }
    }
}