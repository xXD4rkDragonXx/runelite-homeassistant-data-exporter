package haexporterplugin.data;

import lombok.EqualsAndHashCode;

@EqualsAndHashCode
public class PrayerData {
    private final int current;
    private final int max;

    public PrayerData(int current, int max)
    {
        this.current = current;
        this.max = max;
    }
}
