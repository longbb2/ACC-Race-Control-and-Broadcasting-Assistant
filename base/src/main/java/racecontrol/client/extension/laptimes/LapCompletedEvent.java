/*
 * Copyright (c) 2021 Leonard Schüngel
 * 
 * For licensing information see the included license (LICENSE.txt)
 */
package racecontrol.client.extension.laptimes;

import racecontrol.client.model.Car;
import racecontrol.client.protocol.LapInfo;
import racecontrol.eventbus.Event;

/**
 *
 * @author Leonard
 */
public class LapCompletedEvent 
    extends Event{
    
    private final Car car;
    
    private final int lapTime;

    private final LapInfo lap;

    public LapCompletedEvent(Car car, int lapTime) {
        this(car, lapTime, null);
    }

    public LapCompletedEvent(Car car, int lapTime, LapInfo lap) {
        this.car = car;
        this.lapTime = lapTime;
        this.lap = lap;
    }

    /**
     * The completed lap including its type and validity, may be null.
     */
    public LapInfo getLap() {
        return lap;
    }

    public Car getCar() {
        return car;
    }

    public int getLapTime() {
        return lapTime;
    }
    
    
    
}
