package com.cityissues.report.kafka;

import com.cityissues.events.Topics;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
class KafkaConfig {

    /** One partition keeps a global order, so replaying the topic rebuilds the read model exactly. */
    @Bean
    NewTopic cityReportsTopic() {
        return TopicBuilder.name(Topics.CITY_REPORTS)
                .partitions(1)
                .replicas(1)
                .config("retention.ms", "-1")
                .build();
    }
}
