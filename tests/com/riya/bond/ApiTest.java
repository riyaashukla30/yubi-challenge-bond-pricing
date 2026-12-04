package com.riya.bond;

import com.riya.bond.api.Application;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = Application.class)
@AutoConfigureMockMvc
class ApiTest {

    @Autowired
    private MockMvc mvc;

    private static String request(String maturity) {
        return """
                {"bond": {"issueDate": "2025-03-15", "maturityDate": "%s", "couponRate": 0.08,
                          "frequency": 2, "dayCount": "THIRTY_360"},
                 "settlement": "2026-12-03", "yield": 0.09}
                """.formatted(maturity);
    }

    @Test
    void pricesABond() throws Exception {
        mvc.perform(post("/api/price").contentType(MediaType.APPLICATION_JSON)
                        .content(request("2031-03-15")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cleanPrice").isNumber());
    }

    @Test
    void rejectsMaturityBeforeIssue() throws Exception {
        mvc.perform(post("/api/price").contentType(MediaType.APPLICATION_JSON)
                        .content(request("2020-03-15")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").exists());
    }
}
