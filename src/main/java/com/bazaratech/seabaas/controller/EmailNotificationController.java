package com.bazaratech.seabaas.controller;

import com.bazaratech.seabaas.dto.response.EmailNotificationResponseDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.enums.NotificationEventType;
import com.bazaratech.seabaas.services.EmailNotificationService;
import com.bazaratech.seabaas.util.CommonUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Email Notifications", description = "Email Notification Service API")
@CrossOrigin
@RestController
@RequestMapping("/api/v1/email-notifications")
@RequiredArgsConstructor
public class EmailNotificationController {

    private final EmailNotificationService emailNotificationService;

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
