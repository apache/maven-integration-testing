/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package org.apache.maven.it;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

import org.apache.maven.shared.verifier.Verifier;
import org.apache.maven.shared.verifier.util.ResourceExtractor;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

/**
 * Verify that a core extension loaded from {@code .mvn/extensions.xml} can look up components through the
 * {@code PlexusContainer} while the thread context class loader is its own realm.
 * <a href="https://github.com/apache/maven/issues/14185">gh-14185</a>
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class MavenITgh14185CoreExtensionLookupTest extends AbstractMavenIntegrationTestCase {

    private static final String[] ROLES = {
        "org.apache.maven.project.ProjectBuilder",
        "org.apache.maven.plugin.BuildPluginManager",
        "org.apache.maven.artifact.resolver.ArtifactResolver",
        "org.apache.maven.repository.legacy.WagonManager"
    };

    public MavenITgh14185CoreExtensionLookupTest() {
        super("[3.9.0,4.0.0-alpha-1)");
    }

    @Test
    @Order(1)
    public void installExtension() throws Exception {
        File projectDir = ResourceExtractor.simpleExtractResources(getClass(), "/gh-14185-core-extension-lookup");

        Verifier verifier = newVerifier(new File(projectDir, "extension").getAbsolutePath());
        verifier.addCliArgument("install");
        verifier.execute();
        verifier.verifyErrorFreeLog();
    }

    @Test
    public void testLookupFromCoreExtensionRealm() throws Exception {
        File projectDir = ResourceExtractor.simpleExtractResources(getClass(), "/gh-14185-core-extension-lookup");
        File project = new File(projectDir, "project");

        Verifier verifier = newVerifier(project.getAbsolutePath());
        verifier.deleteDirectory("target");
        verifier.addCliArgument("validate");
        verifier.execute();
        verifier.verifyErrorFreeLog();

        Properties results = new Properties();
        try (InputStream in = new FileInputStream(new File(project, "target/lookup.properties"))) {
            results.load(in);
        }

        List<String> failed = new ArrayList<>();
        for (String role : ROLES) {
            String result = results.getProperty(role);
            if (result == null || result.startsWith("FAIL:")) {
                failed.add(role + " -> " + result);
            }
        }
        Assertions.assertTrue(failed.isEmpty(), "Lookups from the core extension realm failed: " + failed);
    }
}
