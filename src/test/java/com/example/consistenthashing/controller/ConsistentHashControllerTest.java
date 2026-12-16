package com.example.consistenthashing.controller;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

@SpringBootTest
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class ConsistentHashControllerTest {

    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    @Test
    void routeReturns503WhenRingIsEmpty() throws Exception {
        mockMvc.perform(get("/api/v1/route").param("key", "my-key"))
                .andExpect(status().isServiceUnavailable());
    }

    @Test
    void addListRouteAndDeleteLifecycle() throws Exception {
        mockMvc.perform(post("/api/v1/nodes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nodeId": "cache-1", "virtualNodes": 100}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nodeId", is("cache-1")))
                .andExpect(jsonPath("$.virtualNodes", is(100)));

        mockMvc.perform(post("/api/v1/nodes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nodeId": "cache-2"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nodeId", is("cache-2")))
                .andExpect(jsonPath("$.virtualNodes", is(150)));

        mockMvc.perform(get("/api/v1/nodes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalPhysicalNodes", is(2)))
                .andExpect(jsonPath("$.totalVirtualNodes", is(250)))
                .andExpect(jsonPath("$.nodes", hasSize(2)));

        mockMvc.perform(get("/api/v1/route").param("key", "user:42"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.key", is("user:42")))
                .andExpect(jsonPath("$.nodeId").isNotEmpty());

        mockMvc.perform(get("/api/v1/route/replicas")
                        .param("key", "user:42")
                        .param("count", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nodes", hasSize(2)));

        mockMvc.perform(post("/api/v1/route/batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"keys": ["k1", "k2", "k3"]}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.routes", hasSize(3)));

        mockMvc.perform(delete("/api/v1/nodes/cache-1"))
                .andExpect(status().isNoContent());

        mockMvc.perform(delete("/api/v1/nodes/cache-1"))
                .andExpect(status().isNotFound());
    }

    @Test
    void duplicateNodeReturns409Conflict() throws Exception {
        mockMvc.perform(post("/api/v1/nodes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nodeId": "cache-1"}
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/nodes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nodeId": "cache-1"}
                                """))
                .andExpect(status().isConflict());
    }
}
