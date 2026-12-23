package haexporterplugin.utils;

import haexporterplugin.HAExporterConfig;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;

import javax.inject.Inject;
import javax.inject.Singleton;

@Slf4j
@Singleton
public class TickUtils {
    // Lowest update rate; a value saved before this limit existed is raised to it
    public static final int MIN_SEND_RATE = 10;
    // Ticks between messages that only carry a changed state, such as health in combat
    static final int MIN_CHANGE_TICKS = 5;

    // Ticks since the last message
    @Getter
    private int tickCount = 0;
    private boolean changePending;

    @Inject
    private MessageBuilder messageBuilder;

    @Inject
    private HomeAssistUtils homeAssistUtils;

    @Inject
    private HAExporterConfig config;

    @Inject
    private Client client;

    public void onTick(){
        tickCount++;
    }

    public int getSendRate(){
        return Math.max(MIN_SEND_RATE, config.sendRate());
    }

    public void sendOnSendRate(){
        if (tickCount >= getSendRate() || (changePending && tickCount >= MIN_CHANGE_TICKS)){
            sendNow();
        }
    }

    // Sends a changed state at the end of this tick, or once MIN_CHANGE_TICKS have passed since the last message.
    // Changes until then share one message
    public void sendChange(){
        changePending = true;
    }

    public void sendNow(){
        tickCount = 0;
        changePending = false;
        send();
    }

    public void sendShutdown(){
        send();
    }

    // Events and the location trail are cleared as soon as they're serialized, so each is part of one message only.
    // HomeAssistUtils keeps that message for every connection it could not be delivered to
    private void send(){
        if (dropOnSpecialWorld()) return;
        String json = messageBuilder.build();
        messageBuilder.resetEvents();
        messageBuilder.resetLocationTrail();
        homeAssistUtils.sendMessage(json);
    }

    // Nothing is sent from special worlds unless the user opted in. Pending events and trail points are
    // dropped too, so they can't show up later in a message from a normal world.
    private boolean dropOnSpecialWorld(){
        if (config.sendSpecialWorldData() || !WorldUtils.isSpecialWorld(client.getWorldType())){
            return false;
        }
        messageBuilder.resetEvents();
        messageBuilder.resetLocationTrail();
        return true;
    }
}
