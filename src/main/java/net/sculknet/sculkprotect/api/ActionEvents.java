package net.sculknet.sculkprotect.api;

import com.mojang.logging.LogUtils;
//? if fabric {
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
//?} else {
/*
import java.util.concurrent.CopyOnWriteArrayList;
*/
//?}
import org.slf4j.Logger;

public final class ActionEvents {
    private static final Logger LOGGER = LogUtils.getLogger();

    /** Fired on the queue writer thread with the submitted record, usually with ID -1. Listeners must return quickly and schedule game work on the server thread. */
//? if fabric {
    public static final Event<ActionLogged> ACTION_LOGGED = EventFactory.createArrayBacked(ActionLogged.class,
            listeners -> {
                var snapshot = java.util.Arrays.asList(listeners);
                return record -> notifyListeners(snapshot, record);
            });
//?} else {
/*
    public static final ActionLoggedEvent ACTION_LOGGED = new ActionLoggedEvent();

    public static final class ActionLoggedEvent {
        private final CopyOnWriteArrayList<ActionLogged> listeners = new CopyOnWriteArrayList<>();
        private final ActionLogged invoker = record -> notifyListeners(listeners, record);

        public void register(ActionLogged listener) {
            listeners.add(java.util.Objects.requireNonNull(listener));
        }

        public ActionLogged invoker() {
            return invoker;
        }
    }
*/
//?}

    private static void notifyListeners(Iterable<ActionLogged> listeners, ActionRecord record) {
        for (ActionLogged listener : listeners) {
            try {
                listener.onActionLogged(record);
            } catch (Exception | LinkageError failure) {
                LOGGER.warn("Action logged listener failed", failure);
            }
        }
    }

    private ActionEvents() {
    }

    @FunctionalInterface
    public interface ActionLogged {
        void onActionLogged(ActionRecord record);
    }
}
