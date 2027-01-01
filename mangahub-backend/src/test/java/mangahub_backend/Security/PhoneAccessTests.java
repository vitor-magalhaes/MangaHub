package mangahub_backend.Security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import jakarta.servlet.http.Cookie;

@SpringBootTest
@AutoConfigureMockMvc
class PhoneAccessTests {

    private static final String PRIVATE = "/api/suwayomi/status";

    @Autowired
    private MockMvc mvc;

    private static RequestPostProcessor from(String address) {
        return request -> {
            request.setRemoteAddr(address);
            request.setServerName("192.168.1.10");
            return request;
        };
    }

    private static MockHttpServletRequestBuilder login(String password) {
        return post("/api/access/login").with(from("192.168.1.20"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"password\":\"" + password + "\"}");
    }

    private void setPassword(String password) throws Exception {
        mvc.perform(put("/api/phone/password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk());
    }

    @BeforeEach
    void enable() throws Exception {
        setPassword("segredo1");
    }

    @Test
    void computerNeedsNoPassword() throws Exception {
        mvc.perform(get(PRIVATE)).andExpect(status().isOk());
    }

    @Test
    void phoneNeedsToLogIn() throws Exception {
        mvc.perform(get(PRIVATE).with(from("192.168.1.20")))
                .andExpect(status().isUnauthorized());

        Cookie session = mvc.perform(login("segredo1"))
                .andExpect(status().isNoContent())
                .andExpect(cookie().httpOnly(HomeAccessFilter.SESSION_COOKIE, true))
                .andReturn().getResponse().getCookie(HomeAccessFilter.SESSION_COOKIE);

        mvc.perform(get(PRIVATE).cookie(session).with(from("192.168.1.20")))
                .andExpect(status().isOk());

        // Nem com sessão iniciada se muda a palavra-passe pelo telemóvel
        mvc.perform(delete("/api/phone").cookie(session).with(from("192.168.1.20")))
                .andExpect(status().isForbidden());

        // Uma palavra-passe nova termina as sessões antigas
        setPassword("segredo2");
        mvc.perform(get(PRIVATE).cookie(session).with(from("192.168.1.20")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void outsideTheHomeNetworkEverythingIsBlocked() throws Exception {
        mvc.perform(get("/api/access").with(from("8.8.8.8")))
                .andExpect(status().isForbidden());
    }

    @Test
    void foreignHostNameIsNotTreatedAsTheComputer() throws Exception {
        mvc.perform(get(PRIVATE).with(from("127.0.0.1")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void repeatedFailuresLockTheLogin() throws Exception {
        for (int i = 0; i < 5; i++) {
            mvc.perform(login("errada123")).andExpect(status().isUnauthorized());
        }
        mvc.perform(login("segredo1")).andExpect(status().isTooManyRequests());
    }

    @Test
    void statusTellsThePhoneWhatToShow() throws Exception {
        mvc.perform(get("/api/access").with(from("192.168.1.20")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.local").value(false))
                .andExpect(jsonPath("$.enabled").value(true))
                .andExpect(jsonPath("$.allowed").value(false));
    }
}
