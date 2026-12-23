package haexporterplugin.data;

import lombok.EqualsAndHashCode;

@EqualsAndHashCode
public class HealthData {
    private final int current;
    private final int max;

    public HealthData(int current, int max)
    {
        this.current = current;
        this.max = max;
    }
}
