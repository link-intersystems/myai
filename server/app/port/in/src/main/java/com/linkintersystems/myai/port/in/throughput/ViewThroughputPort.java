package com.linkintersystems.myai.port.in.throughput;

import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.domain.throughput.ModelThroughput;
import java.util.List;

public interface ViewThroughputPort {

    List<ModelThroughput> throughputOf(LlmServiceId service);
}
