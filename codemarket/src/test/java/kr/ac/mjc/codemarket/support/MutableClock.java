package kr.ac.mjc.codemarket.support;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import kr.ac.mjc.codemarket.common.config.TimeConfig;

/** 시간을 직접 움직이는 테스트용 시계. 시작 시각은 2026-11-16(월) 10:00 KST다. */
public class MutableClock extends Clock {

    private static final Instant START = Instant.parse("2026-11-16T01:00:00Z");

    private Instant now = START;

    public void advance(Duration duration) {
        now = now.plus(duration);
    }

    public void reset() {
        now = START;
    }

    @Override
    public ZoneId getZone() {
        return TimeConfig.ZONE;
    }

    @Override
    public Clock withZone(ZoneId zone) {
        return this;
    }

    @Override
    public Instant instant() {
        return now;
    }
}
