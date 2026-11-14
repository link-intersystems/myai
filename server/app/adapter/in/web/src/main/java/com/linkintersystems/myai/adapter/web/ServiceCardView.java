package com.linkintersystems.myai.adapter.web;

import com.linkintersystems.myai.port.in.service.LlmServiceSummary;
import java.util.List;
import java.util.Optional;

public record ServiceCardView(LlmServiceSummary service, Optional<String> panel, List<DeviceCardView> devices) {
}
