package co.peerless.seabaas.controller;

import co.peerless.seabaas.batch.EmailNotificationScheduler;
import co.peerless.seabaas.dto.response.EmailNotificationResponseDto;
import co.peerless.seabaas.dto.response.ResponseBodyWrapperDto;
import co.peerless.seabaas.dto.response.ResponseStatusDto;
import co.peerless.seabaas.enums.NotificationEventType;
import co.peerless.seabaas.services.EmailNotificationService;
import co.peerless.seabaas.util.CommonUtil;
import co.peerless.seabaas.util.LoggerUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Defines Email Notification APIs
 */
//@Slf4j
@Tag(name = "Email Notifications", description = "Email Notification Service API")
@CrossOrigin
@RestController
@RequestMapping("/api/v1/email-notifications")
@RequiredArgsConstructor
public class EmailNotificationController {

    private final EmailNotificationService emailNotificationService;
    private final EmailNotificationScheduler emailNotificationScheduler;
    @Autowired
    private LoggerUtil log;

    @PostMapping(value = "/run")
    public ResponseEntity<ResponseStatusDto> triggerEmailNotificationJob() {
        try {
            emailNotificationScheduler.init();
        } catch (Exception exception) {
            log.error("EmailNotificationController | triggerEmailNotificationJob | Exception {}", exception.getLocalizedMessage());
        }
        ResponseStatusDto responseStatus = new ResponseStatusDto();
        responseStatus.setStatusCode("200");
        responseStatus.setStatusDesc("Email Notification job was triggered successfully.");
        return ResponseEntity.ok(responseStatus);
    }

    /**
     * Defines endpoint for fetching all email notifications sent for different transaction events in a paginated manner.
     * @param page - The page number
     * @param size - The page size
     * @return - Paginated result.
     */
    @Operation(summary = "Get all email notifications", description = "Retrieve a paginated list of all email notifications")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @GetMapping(value = "/all", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<Page<EmailNotificationResponseDto>>> getAllEmailNotifications(
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "50") int size) {

        return ResponseEntity.ok(emailNotificationService.retrieveAllEmailNotifications(CommonUtil.pageable(page, size)));
    }

    /**
     * Defines endpoint for fetching all email notifications sent for the specified {@code notificationEventType}  in a paginated manner.
     * @param page - The page number
     * @param size - The page size
     * @param notificationEventType - The type of the event
     * @return Paginated result.
     */
    @Operation(summary = "Get all email notifications by notificationEventType", description = "Retrieve a paginated list of all email notifications by notificationEventType")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @GetMapping(value = "/filter", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<Page<EmailNotificationResponseDto>>> filterEmailNotificationsByNotificationEventType(
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "50") int size,
            @RequestParam(value = "notificationEventType", required = true) NotificationEventType notificationEventType) {

        return ResponseEntity.ok(emailNotificationService.fetchEmailNotificationsByNotificationEventType(notificationEventType, CommonUtil.pageable(page, size)));
    }
}
