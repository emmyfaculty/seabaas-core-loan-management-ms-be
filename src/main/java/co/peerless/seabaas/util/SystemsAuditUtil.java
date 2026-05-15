package co.peerless.seabaas.util;

import co.peerless.seabaas.client.audit.AuditDto;
import co.peerless.seabaas.client.audit.AuditLogPublisherService;
import co.peerless.seabaas.client.audit.AuditResponseDto;
import co.peerless.seabaas.client.user.UserProfileDto;
import com.google.gson.Gson;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang.StringUtils;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.CompletableFuture;
import java.util.zip.CRC32;
import java.util.zip.Checksum;

import static co.peerless.seabaas.util.CommonUtil.extractBranchCode;
import static co.peerless.seabaas.util.CommonUtil.extractBranchName;

@Slf4j
@Service
public class SystemsAuditUtil {

    public static CompletableFuture<AuditResponseDto> publishLogManagementEvents(
            UserProfileDto userProfile,
            AuditLogPublisherService auditLogPublisherService,
            LocalDateTime startTime, String activityType, String status,
            String oldPayload, String newPayload, String affectedColumns, String debitAccountLedgers,
            String creditAccountLedgers, String loanEntryInformation, String loanAmount, String loanProduct, String customerId, String customerAccountId, HttpServletRequest httpServletRequest) {

        CompletableFuture<AuditResponseDto> future = null;
        
        try {
            UserProfileDto userProfileDto =  userProfile != null ? userProfile : CommonUtil.getCurrentUserProfile();
            AuditDto requestPayload = formulateAuditRequestPayload(userProfileDto, startTime, activityType,
                    status, httpServletRequest, oldPayload, newPayload, affectedColumns, debitAccountLedgers, creditAccountLedgers,
                    loanEntryInformation, loanAmount, loanProduct, customerId, customerAccountId);

            future = auditLogPublisherService.publishAuditLogsAsync(requestPayload);

            future.thenAccept(auditResponseDto -> {
                if (auditResponseDto.getResponseCode().equals("00")) {
                    log.info("Audit log successfully published for activity: {}", activityType);
                } else {
                    log.error("Failed to publish audit log for activity: {}. Error: {}", activityType, auditResponseDto.getResponseMessage());
                }
            }).exceptionally(ex -> {
                log.error("Error occurred while publishing audit log for activity: {}", activityType, ex);
                return null;
            });

        } catch(Exception ex) {
            log.error("Error occurred while publishing audit log for activity: {}", activityType, ex);

        } 
        
        return future;    
        
    }


    private static AuditDto formulateAuditRequestPayload(UserProfileDto userProfileDto, LocalDateTime startTime,
                                                         String activityType, String status,
                                                         HttpServletRequest httpServletRequest, String oldPayload, String newPayload, String affectedColumns, String debitAccountLedgers,
                                                         String creditAccountLedgers, String loanEntryInformation, String loanAmount, String loanProduct, String customerId, String customerAccountId){

        String token = CommonUtil.getCurrentUserToken();

        assert userProfileDto != null && userProfileDto.getBranch_code() != null;
        String branchCode = userProfileDto.getBranch_code().isEmpty() ? "HQ" : extractBranchCode(userProfileDto.getBranch_code().get(0));
        String branchName = userProfileDto.getBranch_code().isEmpty() ? "HQ" : extractBranchName(userProfileDto.getBranch_code().get(0));
        String role = "Admin"; // TODO: Default role - Change this to blank when user profiles are properly populated


        if (!Boolean.TRUE.equals(userProfileDto.getIs_superuser()) && userProfileDto.getRoles() != null
                && !userProfileDto.getRoles().isEmpty() && userProfileDto.getRoles().get(0) != null && !userProfileDto.getRoles().get(0).isEmpty()) {
            role = userProfileDto.getRoles().get(0);
        }
        String MICROSERVICE_NAME = "Credit Management";
        String MICROSERVICE_ID = "credit-mgt";

        AuditDto auditRequest = new AuditDto();
        auditRequest.setAuditID(generateAuditTraceNo(userProfileDto, token));
        auditRequest.setStartDate(String.valueOf(startTime));
        auditRequest.setRoleId(role);
        auditRequest.setMicroserviceName(MICROSERVICE_NAME);
        auditRequest.setUserActivityType(activityType);
        auditRequest.setFullName(String.format("%s %s", userProfileDto.getFirstname(), userProfileDto.getLastname()));
        auditRequest.setEndDate(getFormattedDate() );
        auditRequest.setLastLogin(resolveLastLogin(userProfileDto));
        auditRequest.setIpAddress(getServerIPAddress());
        auditRequest.setLocation(httpServletRequest.getLocalName());
        auditRequest.setSourceIP(getClientIpAddress(httpServletRequest));
        auditRequest.setRole(role);
        auditRequest.setRoleId(role);
        auditRequest.setTimestamp(getFormattedDate());
        auditRequest.setEndpointName(httpServletRequest.getRequestURI());
        auditRequest.setClientInfo(getClientInfo(httpServletRequest));
        auditRequest.setActionStatus(status);
        auditRequest.setAction(activityType);
        auditRequest.setBranchName(branchName);
        auditRequest.setBranchCode(branchCode);
        auditRequest.setUserID(String.valueOf(userProfileDto.getId()));
        auditRequest.setUserName(userProfileDto.getEmail());
        auditRequest.setModule(MICROSERVICE_NAME);
        auditRequest.setModuleID(MICROSERVICE_ID);
        auditRequest.setOldValuesJson(oldPayload);
        auditRequest.setNewValuesJson(newPayload);
        auditRequest.setSessionID(StringUtils.isNotBlank(userProfileDto.getSessionId()) ? userProfileDto.getSessionId() : token);//
        auditRequest.setAffectedColumns(affectedColumns);
        auditRequest.setDebitAccountLedger(debitAccountLedgers);
        auditRequest.setCreditAccountLedger(creditAccountLedgers);
        auditRequest.setLoanEntryInformation(loanEntryInformation);
        auditRequest.setLoanAmount(loanAmount);
        auditRequest.setLoanProduct(loanProduct);
        auditRequest.setCustomerId(customerAccountId);
        auditRequest.setCustomerAccountId(customerAccountId);

        log.info("SystemsAuditUtil | formulateAuditRequestPayload | Request: {}", new Gson().toJson(auditRequest));
        return auditRequest;
    }

    private static int generateAuditTraceNo(UserProfileDto userProfileDto, String token){
        return Math.abs(computeCheckSum(String.format("%s%s",userProfileDto,getFormattedDate())));
    }

    private static String resolveLastLogin(UserProfileDto userProfileDto) {
        if (StringUtils.isNotBlank(userProfileDto.getLast_login())) {
            return userProfileDto.getLast_login();
        }

        if (StringUtils.isNotBlank(userProfileDto.getPrev_last_login())) {
            return userProfileDto.getPrev_last_login();
        }

        return getFormattedDate();
    }

    public static int computeCheckSum(String content){
        byte[] bytes = content.getBytes();
        Checksum crc32 = new CRC32();
        crc32.update(bytes, 0, bytes.length);
        long checksumValue = crc32.getValue();
        return (int) checksumValue;
    }

    private static String getClientIpAddress(HttpServletRequest request) {
        String ipAddress = request.getHeader("X-Forwarded-For");

        if (ipAddress == null || ipAddress.isEmpty() || "unknown".equalsIgnoreCase(ipAddress)) {
            ipAddress = request.getHeader("Proxy-Client-IP");
        }
        if (ipAddress == null || ipAddress.isEmpty() || "unknown".equalsIgnoreCase(ipAddress)) {
            ipAddress = request.getHeader("WL-Proxy-Client-IP");
        }
        if (ipAddress == null || ipAddress.isEmpty() || "unknown".equalsIgnoreCase(ipAddress)) {
            ipAddress = request.getHeader("HTTP_X_FORWARDED_FOR");
        }
        if (ipAddress == null || ipAddress.isEmpty() || "unknown".equalsIgnoreCase(ipAddress)) {
            ipAddress = request.getHeader("HTTP_X_FORWARDED");
        }
        if (ipAddress == null || ipAddress.isEmpty() || "unknown".equalsIgnoreCase(ipAddress)) {
            ipAddress = request.getHeader("HTTP_X_CLUSTER_CLIENT_IP");
        }
        if (ipAddress == null || ipAddress.isEmpty() || "unknown".equalsIgnoreCase(ipAddress)) {
            ipAddress = request.getHeader("HTTP_CLIENT_IP");
        }
        if (ipAddress == null || ipAddress.isEmpty() || "unknown".equalsIgnoreCase(ipAddress)) {
            ipAddress = request.getHeader("HTTP_FORWARDED_FOR");
        }
        if (ipAddress == null || ipAddress.isEmpty() || "unknown".equalsIgnoreCase(ipAddress)) {
            ipAddress = request.getHeader("HTTP_FORWARDED");
        }
        if (ipAddress == null || ipAddress.isEmpty() || "unknown".equalsIgnoreCase(ipAddress)) {
            ipAddress = request.getHeader("HTTP_VIA");
        }
        if (ipAddress == null || ipAddress.isEmpty() || "unknown".equalsIgnoreCase(ipAddress)) {
            ipAddress = request.getHeader("REMOTE_ADDR");
        }
        if (ipAddress == null || ipAddress.isEmpty() || "unknown".equalsIgnoreCase(ipAddress)) {
            ipAddress = request.getRemoteAddr();
        }

        return ipAddress;
    }
    public static String getClientInfo(HttpServletRequest request) {
        String userAgent = request.getHeader("User-Agent");
        String acceptLanguage = request.getHeader("Accept-Language");
        String browserInfo = parseUserAgent(userAgent);

        return browserInfo + ", Accept-Language: " + acceptLanguage;
    }

    private static String parseUserAgent(String userAgent) {
        if (userAgent != null) {
            if (userAgent.contains("MSIE")) {
                return "Internet Explorer";
            } else if (userAgent.contains("Chrome")) {
                return "Chrome";
            } else if (userAgent.contains("Firefox")) {
                return "Firefox";
            } else if (userAgent.contains("Safari")) {
                return "Safari";
            } else if (userAgent.contains("Opera")) {
                return "Opera";
            }
        }
        return "Unknown Browser";
    }
    public static String getServerIPAddress() {
        try {
            // Get the local host address
            InetAddress localhost = InetAddress.getLocalHost();

            // Return the host address
            return localhost.getHostAddress();
        } catch (UnknownHostException e) {
            // Handle the case where the host address cannot be determined
            log.error("Exception: "+e.getLocalizedMessage());
            return null; // Or throw an exception or return a default value
        }
    }

    public static String getFormattedDate() {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);

        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss'Z'");

        return now.format(formatter);
    }

    @Async
    public void populateSuccessCallLoanUpload(UserProfileDto userProfileDto, AuditLogPublisherService auditLogPublisherService,
                                    String request, String oldPayload, LocalDateTime startTime, String activityType, String affectedColumns,
                                    String debitAccountLedgers, String creditAccountLedgers, String loanEntryInformation, String loanAmount, String loanProduct, String customerId, String customerAccountId, HttpServletRequest httpServletRequest){

        publishLogManagementEvents(userProfileDto, auditLogPublisherService,
                startTime,activityType,"Success", oldPayload,request, affectedColumns,
                debitAccountLedgers, creditAccountLedgers, loanEntryInformation, loanAmount, loanProduct, customerId, customerAccountId, httpServletRequest);
    }


    @Async
    public void populateSuccessCall(AuditLogPublisherService auditLogPublisherService,
                                    String request, String oldPayload, LocalDateTime startTime, String activityType, String affectedColumns,
                                    String debitAccountLedgers, String creditAccountLedgers, String loanEntryInformation, String loanAmount, String loanProduct, String customerId, String customerAccountId, HttpServletRequest httpServletRequest){
                                                    
        publishLogManagementEvents(null, auditLogPublisherService,
                startTime,activityType,"Success", oldPayload,request, affectedColumns,
                debitAccountLedgers, creditAccountLedgers, loanEntryInformation, loanAmount, loanProduct, customerId, customerAccountId, httpServletRequest);
    }

    //Todo: Remove this after testing. The purpose of this overloading is to quickly deliver this task
    public void populateSuccessCall(AuditLogPublisherService auditLogPublisherService,
                                    String request, String oldPayload, LocalDateTime startTime, String activityType, String affectedColumns, String loanEntryInformation, String customerId, String customerAccountId, HttpServletRequest httpServletRequest){

        publishLogManagementEvents(null, auditLogPublisherService,
                startTime,activityType,"Success", oldPayload,request, affectedColumns,
                "", "", loanEntryInformation, "", "", customerId, customerAccountId, httpServletRequest);
    }

    //Todo: Remove this after testing. The purpose of this overloading is to quickly deliver this task
    public void populateUnsuccessfulCall(AuditLogPublisherService auditLogPublisherService,
                                         String request, String oldPayload, LocalDateTime startTime, String activityType, String affectedColumns, String loanEntryInformation, String customerId, String customerAccountId, HttpServletRequest httpServletRequest){
        publishLogManagementEvents(null, auditLogPublisherService,
                startTime,activityType,"Failed", oldPayload,request, affectedColumns,
                "", "", loanEntryInformation, "", "", customerId, customerAccountId, httpServletRequest);
    }


    public void populateUnsuccessfulCall(AuditLogPublisherService auditLogPublisherService,
                                         String request, String oldPayload, LocalDateTime startTime, String activityType, String affectedColumns,
                                         String debitAccountLedgers, String creditAccountLedgers, String loanEntryInformation, String loanAmount, String loanProduct, String customerId, String customerAccountId, HttpServletRequest httpServletRequest){
        publishLogManagementEvents(null, auditLogPublisherService,
                startTime,activityType,"Failed", oldPayload,request, affectedColumns,
                debitAccountLedgers, creditAccountLedgers, loanEntryInformation, loanAmount, loanProduct, customerId, customerAccountId, httpServletRequest);
    }
    public String getRequestBody(HttpServletRequest request) {
        StringBuilder requestBody = new StringBuilder();

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(request.getInputStream()))) {
            String line;
            while (true) {
                try {
                    if ((line = reader.readLine()) == null) break;
                } catch (IOException e) {
                    log.error("SystemsAuditUtil | getRequestBody | Error: {}", e.getLocalizedMessage());
                    break;
                }
                requestBody.append(line);
            }
        } catch (IOException e) {
            log.error("SystemsAuditUtil | getRequestBody | Error: {}", e.getLocalizedMessage());
        }
        log.info("SystemsAuditUtil | getRequestBody | RequestBody: {}", requestBody);
        return requestBody.toString();
    }
}
