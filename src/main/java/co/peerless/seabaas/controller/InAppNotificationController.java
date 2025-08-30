package co.peerless.seabaas.controller;

import co.peerless.seabaas.client.user.RetrieveUserDetailsService;
import co.peerless.seabaas.client.user.UserProfileDto;
import co.peerless.seabaas.dto.response.ResponseBodyWrapperDto;
import co.peerless.seabaas.services.InAppNotificationService;
import co.peerless.seabaas.util.CommonUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * Defines In App Notification APIs
 */
@Tag(name = "In App Notification")
@RequestMapping("/api/v1/in-app-notifications")
@RestController
@CrossOrigin
public class InAppNotificationController {

    private final InAppNotificationService inAppNotificationService;
    private final RetrieveUserDetailsService retrieveUserDetailsService;

    @Autowired
    public InAppNotificationController(final InAppNotificationService inAppNotificationService,
                                       final RetrieveUserDetailsService retrieveUserDetailsService) {
        this.inAppNotificationService = inAppNotificationService;
        this.retrieveUserDetailsService = retrieveUserDetailsService;
    }

    /**
     * Defines an endpoint for fetching all in-app notifications logged for the current logged in user.
     * @return - List of in-app notifications logged for the current user
     */
    @Operation(summary = "Fetch In-App Notifications", description = "Fetch all in-app notifications for a logged in app user")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = Map.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })

    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<List<String>>> fetchAllInAppNotifications(){

        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        return ResponseEntity.ok(inAppNotificationService.fetchNotification(userProfile));
    }
}
