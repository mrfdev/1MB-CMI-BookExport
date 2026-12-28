package com.mrfloris.exportbook;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

/** Build metadata generated from Gradle's single source of truth. */
record BuildInfo(
        String version,
        String buildNumber,
        String artifactFileName,
        String javaTarget,
        String paperTarget,
        String paperApiVersion,
        String paperBuild,
        String paperChannel,
        String paperServerJarFileName,
        String paperServerSha256,
        String docsUrl,
        String sourceUrl
) {
    static BuildInfo load() throws IOException {
        Properties properties = new Properties();
        try (InputStream input = BuildInfo.class.getResourceAsStream("/build-info.properties")) {
            if (input == null) {
                throw new IOException("Missing build-info.properties in BookExport.");
            }
            properties.load(input);
        }
        for (String key : new String[] {
                "version", "buildNumber", "artifactFileName", "javaTarget", "paperTarget", "paperApiVersion",
                "paperBuild", "paperChannel", "paperServerJarFileName", "paperServerSha256", "docsUrl", "sourceUrl"
        }) {
            if (properties.getProperty(key, "").isBlank()) {
                throw new IOException("Invalid build-info.properties entry: " + key);
            }
        }

        return new BuildInfo(
                properties.getProperty("version"),
                properties.getProperty("buildNumber"),
                properties.getProperty("artifactFileName"),
                properties.getProperty("javaTarget"),
                properties.getProperty("paperTarget"),
                properties.getProperty("paperApiVersion"),
                properties.getProperty("paperBuild"),
                properties.getProperty("paperChannel"),
                properties.getProperty("paperServerJarFileName"),
                properties.getProperty("paperServerSha256"),
                properties.getProperty("docsUrl"),
                properties.getProperty("sourceUrl")
        );
    }
}
