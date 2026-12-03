package com.chessarena;

import com.chessarena.repository.PlayerRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class ChessArenaApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PlayerRepository playerRepository;

    @Test
    void contextLoadsAndSeedsDemoAccounts() {
        assertThat(playerRepository.findByUsername("alice")).isPresent();
        assertThat(playerRepository.findByUsername("bob")).isPresent();
        assertThat(playerRepository.findByUsername("spectator")).isPresent();
        assertThat(playerRepository.findByUsername("admin")).isPresent();
    }

    @Test
    void lobbyIsAccessibleWithoutLogin() throws Exception {
        mockMvc.perform(get("/lobby")).andExpect(status().isOk());
    }

    @Test
    @WithMockUser(username = "alice", roles = {"PLAYER"})
    void playerCannotAccessAdminPanel() throws Exception {
        mockMvc.perform(get("/admin")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "admin", roles = {"ADMIN"})
    void adminCanAccessAdminPanel() throws Exception {
        mockMvc.perform(get("/admin")).andExpect(status().isOk());
    }
}
