package com.linkintersystems.myai.plugins.ollama;

interface JobStatus {

    void report(JobProgress progress);

    boolean cancelled();
}
