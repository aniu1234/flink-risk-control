package com.qinyadan.risk.control.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.qinyadan.risk.control.RiskControlApplication;
import com.qinyadan.risk.control.entity.Rule;
import com.qinyadan.risk.control.service.RuleService;
import com.qinyadan.risk.platform.redis.RedisClient;
import io.temporal.client.WorkflowClient;
import io.temporal.serviceclient.WorkflowServiceStubs;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(
        classes = RiskControlApplication.class,
        properties = {
            "riskflow.security.jwt-secret=riskflow-test-secret-at-least-32-bytes",
            "riskflow.legacy-demo-api.enabled=true"
        })
@AutoConfigureMockMvc
public class RuleControllerTest {

    @Autowired private MockMvc mockMvc;

    @MockBean(name = "controlQuotaRedisClient")
    private RedisClient controlQuotaRedisClient;

    @MockBean(name = "temporalServiceStubs")
    private WorkflowServiceStubs temporalServiceStubs;

    @MockBean(name = "temporalWorkflowClient")
    private WorkflowClient temporalWorkflowClient;

    @MockBean private RuleService ruleService;

    @Test
    public void testGetRules() throws Exception {
        Page<Rule> page = new Page<>(1, 10);
        doReturn(page).when(ruleService).page(any(Page.class), any(LambdaQueryWrapper.class));

        mockMvc.perform(get("/api/rules?page=1&pageSize=10"))
                .andDo(print())
                .andExpect(status().isOk());
    }
}
