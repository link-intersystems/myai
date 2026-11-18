package com.linkintersystems.myai.adapter.web;

import com.linkintersystems.myai.port.in.service.LlmServiceStatus;

public record AssignedServiceView(String id, String name, LlmServiceStatus status) {
}
