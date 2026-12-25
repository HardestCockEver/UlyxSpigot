package org.bukkit.conversations;

import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

@Deprecated(forRemoval = true)
public class InactivityConversationCanceller implements ConversationCanceller {
    protected Plugin plugin;
    protected int timeoutSeconds;
    protected Conversation conversation;
    private int taskId = -1;

    public InactivityConversationCanceller(@NotNull Plugin plugin, int timeoutSeconds) {
        this.plugin = plugin;
        this.timeoutSeconds = timeoutSeconds;
    }

    @Override
    public void setConversation(@NotNull Conversation conversation) {
        this.conversation = conversation;
        this.startTimer();
    }

    @Override
    public boolean cancelBasedOnInput(@NotNull ConversationContext context, @NotNull String input) {
        this.stopTimer();
        this.startTimer();
        return false;
    }

    @NotNull
    @Override
    public ConversationCanceller clone() {
        return new InactivityConversationCanceller(this.plugin, this.timeoutSeconds);
    }

    private void startTimer() {
        this.taskId = this.plugin
            .getServer()
            .getScheduler()
            .scheduleSyncDelayedTask(
                this.plugin,
                new Runnable() {
                    @Override
                    public void run() {
                        if (InactivityConversationCanceller.this.conversation.getState() == Conversation.ConversationState.UNSTARTED) {
                            InactivityConversationCanceller.this.startTimer();
                        } else if (InactivityConversationCanceller.this.conversation.getState() == Conversation.ConversationState.STARTED) {
                            InactivityConversationCanceller.this.cancelling(InactivityConversationCanceller.this.conversation);
                            InactivityConversationCanceller.this.conversation
                                .abandon(
                                    new ConversationAbandonedEvent(InactivityConversationCanceller.this.conversation, InactivityConversationCanceller.this)
                                );
                        }
                    }
                },
                (long)(this.timeoutSeconds * 20)
            );
    }

    private void stopTimer() {
        if (this.taskId != -1) {
            this.plugin.getServer().getScheduler().cancelTask(this.taskId);
            this.taskId = -1;
        }
    }

    protected void cancelling(@NotNull Conversation conversation) {
    }
}
