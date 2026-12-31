package com.campus.market.integration;

import com.campus.market.mapper.ProductMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 真实接口链路集成测试（连本机 MySQL，方法级事务回滚，不污染基线）
 * 仅当设置了 DB_PASSWORD 环境变量时启用，其他队友直接 mvn test 也不会因缺库失败
 * 对应笔记：交易闭环 3/4/5；审查单①运行证据
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@EnabledIfEnvironmentVariable(named = "DB_PASSWORD", matches = ".+")
class ApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private ProductMapper productMapper;

    private JsonNode json(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private String login(String username) throws Exception {
        JsonNode root = json(mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                Map.of("username", username, "password", "123456"))))
                .andExpect(status().isOk())
                .andReturn());
        assertEquals(200, root.get("code").asInt());
        return root.get("data").get("token").asText();
    }

    @Test
    void publicEndpoints_shouldReturnFrozenBaseline() throws Exception {
        JsonNode hello = json(mockMvc.perform(get("/api/hello")).andExpect(status().isOk()).andReturn());
        assertEquals(200, hello.get("code").asInt());

        JsonNode cats = json(mockMvc.perform(get("/api/categories")).andExpect(status().isOk()).andReturn());
        assertEquals(5, cats.get("data").size());

        JsonNode page = json(mockMvc.perform(get("/api/products").param("page", "1").param("size", "5"))
                .andExpect(status().isOk()).andReturn()).get("data");
        assertEquals(12, page.get("total").asInt());
        assertEquals(3, page.get("pages").asInt());
        assertEquals(5, page.get("records").size());
        assertEquals("运动户外", page.get("records").get(0).get("categoryName").asText());
        assertEquals("校园卖家小林", page.get("records").get(0).get("sellerNickname").asText());

        assertEquals(1, json(mockMvc.perform(get("/api/products").param("keyword", "耳机"))
                .andReturn()).get("data").get("total").asInt());
        assertEquals(4, json(mockMvc.perform(get("/api/products").param("categoryId", "1"))
                .andReturn()).get("data").get("total").asInt());
        assertEquals(9, json(mockMvc.perform(get("/api/products").param("status", "在售"))
                .andReturn()).get("data").get("total").asInt());
        assertEquals(1, json(mockMvc.perform(get("/api/products").param("status", "已锁定"))
                .andReturn()).get("data").get("total").asInt());
        assertEquals(1, json(mockMvc.perform(get("/api/products").param("status", "已售出"))
                .andReturn()).get("data").get("total").asInt());
        assertEquals(1, json(mockMvc.perform(get("/api/products").param("status", "已下架"))
                .andReturn()).get("data").get("total").asInt());
    }

    @Test
    void protectedEndpoints_withoutValidToken_shouldReturn401() throws Exception {
        assertEquals(401, json(mockMvc.perform(get("/api/products/mine"))
                .andReturn()).get("code").asInt());
        assertEquals(401, json(mockMvc.perform(get("/api/products/mine")
                        .header("Authorization", "Bearer fake.token.here"))
                .andReturn()).get("code").asInt());
        assertEquals(401, json(mockMvc.perform(post("/api/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"x\",\"categoryId\":1,\"price\":1,\"conditionLabel\":\"全新\"}"))
                .andReturn()).get("code").asInt());
        assertEquals(401, json(mockMvc.perform(post("/api/products/1/off-shelf"))
                .andReturn()).get("code").asInt());
    }

    @Test
    void ownershipAndOffShelf_fullFlow_shouldEnforce403And409() throws Exception {
        String sellerToken = login("seller_demo");
        String buyerToken = login("buyer_demo");

        assertEquals(12, json(mockMvc.perform(get("/api/products/mine")
                        .header("Authorization", "Bearer " + sellerToken)).andReturn())
                .get("data").get("total").asInt());
        assertEquals(0, json(mockMvc.perform(get("/api/products/mine")
                        .header("Authorization", "Bearer " + buyerToken)).andReturn())
                .get("data").get("total").asInt());

        String body = "{\"title\":\"A2测试商品\",\"categoryId\":2,\"price\":9.9,"
                + "\"conditionLabel\":\"九成新\",\"sellerId\":2,\"status\":\"已售出\"}";
        JsonNode created = json(mockMvc.perform(post("/api/products")
                        .header("Authorization", "Bearer " + sellerToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andReturn()).get("data");
        long id = created.get("id").asLong();
        assertEquals(1L, created.get("sellerId").asLong());
        assertEquals("在售", created.get("status").asText());

        assertEquals(400, json(mockMvc.perform(post("/api/products")
                        .header("Authorization", "Bearer " + sellerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"非法分类\",\"categoryId\":999,\"price\":10,\"conditionLabel\":\"全新\"}"))
                .andReturn()).get("code").asInt());

        String editBody = "{\"title\":\"越权修改\",\"categoryId\":2,\"price\":1,\"conditionLabel\":\"全新\"}";
        assertEquals(403, json(mockMvc.perform(put("/api/products/" + id)
                        .header("Authorization", "Bearer " + buyerToken)
                        .contentType(MediaType.APPLICATION_JSON).content(editBody))
                .andReturn()).get("code").asInt());
        assertEquals(403, json(mockMvc.perform(delete("/api/products/" + id)
                        .header("Authorization", "Bearer " + buyerToken))
                .andReturn()).get("code").asInt());
        assertEquals(403, json(mockMvc.perform(post("/api/products/" + id + "/off-shelf")
                        .header("Authorization", "Bearer " + buyerToken))
                .andReturn()).get("code").asInt());

        JsonNode updated = json(mockMvc.perform(put("/api/products/" + id)
                        .header("Authorization", "Bearer " + sellerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"A2测试商品-改\",\"categoryId\":2,\"price\":12.5,"
                                + "\"conditionLabel\":\"八成新\",\"sellerId\":2,\"status\":\"已售出\"}"))
                .andExpect(status().isOk()).andReturn()).get("data");
        assertEquals("在售", updated.get("status").asText());
        assertEquals(1L, updated.get("sellerId").asLong());

        JsonNode off = json(mockMvc.perform(post("/api/products/" + id + "/off-shelf")
                        .header("Authorization", "Bearer " + sellerToken))
                .andExpect(status().isOk()).andReturn()).get("data");
        assertEquals("已下架", off.get("status").asText());
        assertEquals(409, json(mockMvc.perform(post("/api/products/" + id + "/off-shelf")
                        .header("Authorization", "Bearer " + sellerToken))
                .andReturn()).get("code").asInt());

        // 商品 1 处于「已锁定」且有关联订单，不允许下架
        assertEquals(409, json(mockMvc.perform(post("/api/products/1/off-shelf")
                        .header("Authorization", "Bearer " + sellerToken))
                .andReturn()).get("code").asInt());

        assertEquals(200, json(mockMvc.perform(delete("/api/products/" + id)
                        .header("Authorization", "Bearer " + sellerToken))
                .andReturn()).get("code").asInt());
        assertEquals(404, json(mockMvc.perform(get("/api/products/" + id))
                .andReturn()).get("code").asInt());
    }

    @Test
    void compareAndSetStatus_shouldOnlyUpdateWhenExpectMatches() {
        assertEquals(1, productMapper.compareAndSetStatus(1L, "已锁定", "已售出"));
        assertEquals(0, productMapper.compareAndSetStatus(1L, "在售", "已锁定"));
        assertEquals("已售出", productMapper.findDetailView(1L).getStatus());
    }
}
