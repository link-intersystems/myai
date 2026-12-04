package com.linkintersystems.myai.adapter.web;

import com.linkintersystems.myai.domain.throughput.ModelThroughput;
import com.linkintersystems.myai.port.in.service.LlmServiceSummary;
import java.util.List;
import java.util.Optional;

public record ServiceCardView(LlmServiceSummary service, Optional<String> summary, List<DeviceCardView> devices,
        List<ModelThroughput> throughput) {
}
