package net.sculknet.sculkprotect.api;

import com.mojang.logging.LogUtils;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import org.slf4j.Logger;

public final class ActionEvents {
    private static final Logger LOGGER = LogUtils.getLogger();

    /** Fired on the queue writer thread with the submitted record, usually with ID -1. Listeners must return quickly and schedule game work on the server thread. */
    public static final Event<ActionLogged> ACTION_LOGGED = EventFactory.createArrayBacked(ActionLogged.class,
            listeners -> record -> {
                for (ActionLogged listener : listeners) {
                    try {
                        listener.onActionLogged(record);
                    } catch (Exception | LinkageError failure) {
                        LOGGER.warn("Action logged listener failed", failure);
                    }
                }
            });

    private ActionEvents() {
    }

    @FunctionalInterface
    public interface ActionLogged {
        void onActionLogged(ActionRecord record);
    }
}
