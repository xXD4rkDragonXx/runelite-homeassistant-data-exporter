package haexporterplugin.utils;

import haexporterplugin.HAExporterConfig;
import lombok.extern.slf4j.Slf4j;
import net.runelite.client.audio.AudioPlayer;

import javax.inject.Inject;
import java.util.concurrent.ScheduledExecutorService;

@Slf4j
public class EasterEggUtils {
    @Inject
    private AudioPlayer audioPlayer;
    private @Inject HAExporterConfig config;

    private @Inject ScheduledExecutorService executor;

    public void playKebab(){
        if (config.kebab())
            executor.execute(() -> playSound("kebab"));
    }

    public void playGarbage(){
        if (config.garbage())
            executor.execute(() -> playSound("garbage"));
    }

    private void playSound(String file)
    {
        String filename = String.format("/%s.wav", file);

        try
        {
            audioPlayer.play(this.getClass(), filename, 1);
        } catch (Exception e)
        {
            log.error(e.getMessage(), e);
        }
    }
}
