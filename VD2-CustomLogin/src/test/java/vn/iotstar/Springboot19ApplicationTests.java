package vn.iotstar;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import vn.iotstar.security.CustomUserDetailsService;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "EXAMPLE2_USER_PASSWORD=")
@AutoConfigureMockMvc
class Springboot19ApplicationTests {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private CustomUserDetailsService userDetailsService;

    @Test
    void existingAdministratorKeepsAccessAndGetsTheDefaultAvatar() throws Exception {
        String email = jdbc.queryForObject("""
                select top (1) u.email
                from dbo.users u join dbo.roles r on r.id = u.role_id
                where r.name = 'ADMIN' and u.enabled = 1 and u.images is null
                order by u.id
                """, String.class);
        var administrator = userDetailsService.loadUserByUsername(email);

        mvc.perform(get("/").with(user(administrator)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("ROLE_ADMIN")))
                .andExpect(content().string(containsString("/images/avatar-default.png")));

        // The PDF protects this path without defining an admin controller.
        mvc.perform(get("/admin/probe").with(user(administrator)))
                .andExpect(status().isNotFound());
    }
}
