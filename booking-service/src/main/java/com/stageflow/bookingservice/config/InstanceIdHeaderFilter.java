package com.stageflow.bookingservice.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Adds "X-Instance-Id: <service>:<port>" to every response, so you can see which
 * running copy of this service the load balancer picked for a request.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class InstanceIdHeaderFilter extends OncePerRequestFilter {

    private final String instanceId;

    public InstanceIdHeaderFilter(@Value("${eureka.instance.instance-id:unknown}") String instanceId) {
        this.instanceId = instanceId;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        response.setHeader("X-Instance-Id", instanceId);
        filterChain.doFilter(request, response);
    }
}
