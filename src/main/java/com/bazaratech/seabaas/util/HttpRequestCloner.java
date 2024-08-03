package com.bazaratech.seabaas.util;

import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.Map;

public class HttpRequestCloner {

    public static HttpServletRequest cloneRequest(HttpServletRequest request) {
        // Capture request parameters
        Map<String, String[]> parameters = new HashMap<>(request.getParameterMap());

        // Capture request headers
        Map<String, String> headers = new HashMap<>();
        Enumeration<String> headerNames = request.getHeaderNames();
        while (headerNames.hasMoreElements()) {
            String headerName = headerNames.nextElement();
            headers.put(headerName, request.getHeader(headerName));
        }

        String localName = request.getLocalName();

        String requestURI = request.getRequestURI();

        String remoteAddr = request.getRemoteAddr();

        // Ignore request body - not required atm
        //String body = getRequestBody(request);

        // Create a new request wrapper with captured parameters, headers, and body
        return new HttpServletRequestWrapper(request) {
            @Override
            public Map<String, String[]> getParameterMap() {
                return parameters;
            }

            @Override
            public String getLocalName() {
                return localName;
            }

            @Override
            public String getRequestURI() {
                return  requestURI;
            }

            @Override
            public String getRemoteAddr() {
                return remoteAddr;
            }

            @Override
            public Enumeration<String> getParameterNames() {
                return Collections.enumeration(parameters.keySet());
            }

            @Override
            public String[] getParameterValues(String name) {
                return parameters.get(name);
            }

            @Override
            public String getHeader(String name) {
                return headers.get(name);
            }

            @Override
            public Enumeration<String> getHeaderNames() {
                return Collections.enumeration(headers.keySet());
            }

        };
    }

    private static String getRequestBody(HttpServletRequest request) throws IOException {
        StringBuilder stringBuilder = new StringBuilder();
        try (BufferedReader bufferedReader = new BufferedReader(new InputStreamReader(request.getInputStream()))) {
            String line;
            while ((line = bufferedReader.readLine()) != null) {
                stringBuilder.append(line);
            }
        }
        return stringBuilder.toString();
    }
}