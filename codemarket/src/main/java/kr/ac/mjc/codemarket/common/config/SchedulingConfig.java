package kr.ac.mjc.codemarket.common.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * @Scheduled 작업을 켠다. 테스트는 시계를 직접 움직이고 작업 메서드를 불러 확인하므로,
 * application-test.yaml에서 app.scheduling.enabled=false로 꺼서 정각에 작업이 끼어들지 않게 한다.
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "app.scheduling.enabled", havingValue = "true", matchIfMissing = true)
public class SchedulingConfig {
}
