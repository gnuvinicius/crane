package io.garage.orchestration;

import io.garage.infra.entity.Environment;

public record AwsCredentials(
        String accessKeyId,
        String secretAccessKey,
        String region,
        String sessionToken
) {

    public AwsCredentials(Environment env) {
        this.accessKeyId = env.accessKeyId;
        this.secretAccessKey = env.secretAccessKey;
        this.region = env.awsRegion;
    }
}
