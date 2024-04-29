package com.bazaratech.seabaas.util;

import com.bazaratech.seabaas.client.audit.AuditDto;
import com.bazaratech.seabaas.client.audit.AuditLogPublisherService;
import com.bazaratech.seabaas.client.audit.AuditResponseDto;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.google.gson.Gson;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.configurationprocessor.json.JSONObject;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.zip.CRC32;
import java.util.zip.Checksum;
@Slf4j
public class SystemsAuditUtil {
    public static AuditResponseDto publishLogManagementEvents(AuditLogPublisherService auditLogPublisherService, String token,
                                                               UserProfileDto userProfile, LocalDateTime startTime,
                                                              String activityType, String status, HttpServletRequest httpServletRequest
    ,String oldPayload, String newPayload){
        AuditDto requestPayload = formulateAuditRequestPayload(userProfile, token, startTime, activityType,
                status, httpServletRequest,oldPayload,newPayload);

        return auditLogPublisherService.publishAuditLogs(requestPayload, token);
    }

    private static AuditDto formulateAuditRequestPayload(UserProfileDto userProfileDto,
                                                         String token, LocalDateTime startTime,
                                                         String activityType, String status, HttpServletRequest httpServletRequest,
                                                         String oldPayload, String newPayload){
        String branchCode = extractBranchCode(userProfileDto.getBranch_code().get(0));
        String branchName = extractBranchName(userProfileDto.getBranch_code().get(0));
        AuditDto auditRequest = new AuditDto();
        auditRequest.setAuditID(generateAuditTraceNo(userProfileDto, token));
        auditRequest.setStartDate(String.valueOf(startTime));
        auditRequest.setRoleId(userProfileDto.getRoles().get(0));
        String MICROSERVICE_NAME = "Loan-Management";
        auditRequest.setMicroserviceName(MICROSERVICE_NAME);
        auditRequest.setUserActivityType(activityType);
        auditRequest.setFullName(String.format("%s %s", userProfileDto.getFirstname(), userProfileDto.getLastname()));
        auditRequest.setEndDate(getFormattedDate() );
        auditRequest.setLastLogin(userProfileDto.getLast_login());
        auditRequest.setIpAddress(getServerIPAddress());
        auditRequest.setLocation(httpServletRequest.getLocalName());
        auditRequest.setSourceIP(getClientIpAddress(httpServletRequest));
        auditRequest.setRole(userProfileDto.getRoles().stream().toList().toString());
        auditRequest.setTimestamp(getFormattedDate());
        auditRequest.setEndpointName(httpServletRequest.getRequestURI());
        auditRequest.setClientInfo(getClientInfo(httpServletRequest));
        auditRequest.setActionStatus(status);
        auditRequest.setAction(activityType);
        auditRequest.setBranchName(branchName);
        auditRequest.setBranchCode(branchCode);
        auditRequest.setUserID(String.valueOf(userProfileDto.getId()));
        auditRequest.setUserName(userProfileDto.getUsername());
        auditRequest.setModule(MICROSERVICE_NAME);
        auditRequest.setModuleID("LMS1234");
        auditRequest.setOldValuesJson(oldPayload);
        auditRequest.setNewValuesJson(newPayload);

        log.info("SystemsAuditUtil | formulateAuditRequestPayload | Request: {}", new Gson().toJson(auditRequest));
        return auditRequest;
    }

    private static int generateAuditTraceNo(UserProfileDto userProfileDto, String token){
        return Math.abs(computeCheckSum(String.format("%s%s",userProfileDto,getFormattedDate())));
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
            e.printStackTrace();
            return null; // Or throw an exception or return a default value
        }
    }
    public static String extractBranchCode(String jsonString) {
        String branchCode = "";
        try {
            JSONObject jsonObject = new JSONObject(jsonString);
            branchCode = jsonObject.getString("code");
        } catch (Exception e) {
            e.printStackTrace();
        }
        return branchCode;
    }

    public static String extractBranchName(String jsonString) {
        String branchName = "";
        try {
            // Parse the JSON string
            JSONObject jsonObject = new JSONObject(jsonString);

            branchName = jsonObject.getString("name");
        } catch (Exception e) {
            e.printStackTrace();
        }
        return branchName;
    }

    public static String getFormattedDate() {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);

        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss'Z'");

        return now.format(formatter);
    }

    public static AuditResponseDto populateSuccessCall(AuditLogPublisherService auditLogPublisherService, String token,
                                                       UserProfileDto userProfile, HttpServletRequest httpServletRequest,
                                                       String request,String oldPayload, LocalDateTime startTime, String activityType){
        AuditResponseDto responseDto = publishLogManagementEvents(auditLogPublisherService, token,userProfile,
                startTime,activityType,"Success",httpServletRequest,oldPayload,request);
   return responseDto;
    }

    public static AuditResponseDto populateUnsuccessfulCall(AuditLogPublisherService auditLogPublisherService, String token,
                                                       UserProfileDto userProfile, HttpServletRequest httpServletRequest,
                                                       String request,String oldPayload, LocalDateTime startTime, String activityType){
        AuditResponseDto responseDto = publishLogManagementEvents(auditLogPublisherService, token,userProfile,
                startTime,activityType,"Failed",httpServletRequest,oldPayload,request);
        return responseDto;
    }
}
