package com.smartstudy.system;

import com.smartstudy.common.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.List;
import org.springframework.core.io.ClassPathResource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@RestController
@RequestMapping("/api/system")
@Tag(name = "System", description = "Connection status and the 'Coming later' list")
public class SystemController {

    private final SystemStatusService statusService;
    private final CurrentUser currentUser;
    private final List<ComingLaterItem> comingLater;

    public SystemController(SystemStatusService statusService, CurrentUser currentUser, JsonMapper mapper) {
        this.statusService = statusService;
        this.currentUser = currentUser;
        try (InputStream in = new ClassPathResource("registry/coming-later.json").getInputStream()) {
            this.comingLater = List.copyOf(mapper.readValue(in, new TypeReference<List<ComingLaterItem>>() {}));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @GetMapping("/status")
    @Operation(summary = "Is the database, AI, code runner and storage working? (details for admins)")
    public SystemStatus status() {
        return statusService.status(currentUser.isAdmin());
    }

    @GetMapping("/coming-later")
    @Operation(summary = "Features planned for later releases (not available yet)")
    public List<ComingLaterItem> comingLater() {
        return comingLater;
    }
}
