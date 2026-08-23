package com.qinyadan.risk.streaming.cep;

import com.qinyadan.risk.contracts.event.ActivityEvent;
import com.qinyadan.risk.contracts.event.LoginEvent;
import com.qinyadan.risk.contracts.event.OrderEvent;
import java.time.Duration;
import org.apache.flink.cep.nfa.aftermatch.AfterMatchSkipStrategy;
import org.apache.flink.cep.pattern.Pattern;
import org.apache.flink.cep.pattern.conditions.IterativeCondition;
import org.apache.flink.cep.pattern.conditions.SimpleCondition;

/** CEP 模式工厂（Flink 2.x - 带时间窗口） */
public class PatternFactory {

    public static Pattern<LoginEvent, ?> createLoginFailurePattern() {
        return Pattern.<LoginEvent>begin("first", AfterMatchSkipStrategy.skipPastLastEvent())
                .where(
                        new SimpleCondition<LoginEvent>() {
                            @Override
                            public boolean filter(LoginEvent event) {
                                return !event.isSuccess();
                            }
                        })
                .followedBy("second")
                .where(
                        new SimpleCondition<LoginEvent>() {
                            @Override
                            public boolean filter(LoginEvent event) {
                                return !event.isSuccess();
                            }
                        })
                .followedBy("third")
                .where(
                        new SimpleCondition<LoginEvent>() {
                            @Override
                            public boolean filter(LoginEvent event) {
                                return !event.isSuccess();
                            }
                        })
                .within(Duration.ofSeconds(60));
    }

    public static Pattern<LoginEvent, ?> createLoginLocationChangePattern() {
        return Pattern.<LoginEvent>begin("first", AfterMatchSkipStrategy.skipPastLastEvent())
                .where(
                        new SimpleCondition<LoginEvent>() {
                            @Override
                            public boolean filter(LoginEvent event) {
                                return event.isSuccess();
                            }
                        })
                .followedBy("second")
                .where(
                        new IterativeCondition<LoginEvent>() {
                            @Override
                            public boolean filter(LoginEvent event, Context<LoginEvent> context)
                                    throws Exception {
                                if (!event.isSuccess()) return false;
                                LoginEvent previous =
                                        context.getEventsForPattern("first").iterator().next();
                                return changed(previous.getIp(), event.getIp())
                                        || changed(previous.getLocation(), event.getLocation());
                            }
                        })
                .within(Duration.ofSeconds(60));
    }

    public static Pattern<OrderEvent, ?> createOrderFrequentPattern() {
        return Pattern.<OrderEvent>begin("first", AfterMatchSkipStrategy.skipPastLastEvent())
                .where(
                        new SimpleCondition<OrderEvent>() {
                            @Override
                            public boolean filter(OrderEvent event) {
                                return event.getAmount() != null
                                        && event.getAmount().compareTo(java.math.BigDecimal.ZERO)
                                                > 0;
                            }
                        })
                .followedBy("second")
                .where(
                        new SimpleCondition<OrderEvent>() {
                            @Override
                            public boolean filter(OrderEvent event) {
                                return event.getAmount() != null
                                        && event.getAmount().compareTo(java.math.BigDecimal.ZERO)
                                                > 0;
                            }
                        })
                .followedBy("third")
                .where(
                        new SimpleCondition<OrderEvent>() {
                            @Override
                            public boolean filter(OrderEvent event) {
                                return event.getAmount() != null
                                        && event.getAmount().compareTo(java.math.BigDecimal.ZERO)
                                                > 0;
                            }
                        })
                .within(Duration.ofSeconds(60));
    }

    public static Pattern<OrderEvent, ?> createOrderRapidPattern() {
        return Pattern.<OrderEvent>begin("first", AfterMatchSkipStrategy.skipPastLastEvent())
                .where(
                        new SimpleCondition<OrderEvent>() {
                            @Override
                            public boolean filter(OrderEvent event) {
                                return event.getAmount() != null
                                        && event.getAmount()
                                                        .compareTo(new java.math.BigDecimal("100"))
                                                > 0;
                            }
                        })
                .followedBy("second")
                .where(
                        new SimpleCondition<OrderEvent>() {
                            @Override
                            public boolean filter(OrderEvent event) {
                                return event.getAmount() != null
                                        && event.getAmount()
                                                        .compareTo(new java.math.BigDecimal("100"))
                                                > 0;
                            }
                        })
                .within(Duration.ofSeconds(30));
    }

    public static Pattern<ActivityEvent, ?> createActivityFrequentPattern() {
        return Pattern.<ActivityEvent>begin("first", AfterMatchSkipStrategy.skipPastLastEvent())
                .where(
                        new SimpleCondition<ActivityEvent>() {
                            @Override
                            public boolean filter(ActivityEvent event) {
                                return "PARTICIPATE".equals(event.getActionType());
                            }
                        })
                .followedBy("second")
                .where(
                        new SimpleCondition<ActivityEvent>() {
                            @Override
                            public boolean filter(ActivityEvent event) {
                                return "PARTICIPATE".equals(event.getActionType());
                            }
                        })
                .followedBy("third")
                .where(
                        new SimpleCondition<ActivityEvent>() {
                            @Override
                            public boolean filter(ActivityEvent event) {
                                return "PARTICIPATE".equals(event.getActionType());
                            }
                        })
                .followedBy("fourth")
                .where(
                        new SimpleCondition<ActivityEvent>() {
                            @Override
                            public boolean filter(ActivityEvent event) {
                                return "PARTICIPATE".equals(event.getActionType());
                            }
                        })
                .within(Duration.ofSeconds(60));
    }

    public static Pattern<ActivityEvent, ?> createCouponRepeatPattern() {
        return Pattern.<ActivityEvent>begin("first", AfterMatchSkipStrategy.skipPastLastEvent())
                .where(
                        new SimpleCondition<ActivityEvent>() {
                            @Override
                            public boolean filter(ActivityEvent event) {
                                return "CLAIM_COUPON".equals(event.getActionType());
                            }
                        })
                .followedBy("second")
                .where(
                        new SimpleCondition<ActivityEvent>() {
                            @Override
                            public boolean filter(ActivityEvent event) {
                                return "CLAIM_COUPON".equals(event.getActionType());
                            }
                        })
                .followedBy("third")
                .where(
                        new SimpleCondition<ActivityEvent>() {
                            @Override
                            public boolean filter(ActivityEvent event) {
                                return "CLAIM_COUPON".equals(event.getActionType());
                            }
                        })
                .within(Duration.ofSeconds(60));
    }

    private static boolean changed(String previous, String current) {
        return previous != null
                && !previous.isBlank()
                && current != null
                && !current.isBlank()
                && !previous.equals(current);
    }
}
