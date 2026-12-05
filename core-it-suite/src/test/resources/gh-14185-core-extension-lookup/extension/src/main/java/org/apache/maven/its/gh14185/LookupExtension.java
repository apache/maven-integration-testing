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
package org.apache.maven.its.gh14185;

import javax.inject.Inject;
import javax.inject.Named;
import javax.inject.Singleton;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.Properties;

import org.apache.maven.AbstractMavenLifecycleParticipant;
import org.apache.maven.MavenExecutionException;
import org.apache.maven.execution.MavenSession;
import org.codehaus.plexus.PlexusContainer;

/**
 * Looks up a few components through the {@link PlexusContainer}, with the thread context class loader set to the
 * realm of this extension, and records the outcome per role in {@code target/lookup.properties}. It never fails the
 * build, the integration test inspects the file.
 */
@Named
@Singleton
public class LookupExtension extends AbstractMavenLifecycleParticipant {

    private static final String[] ROLES = {
        "org.apache.maven.project.ProjectBuilder",
        "org.apache.maven.plugin.BuildPluginManager",
        "org.apache.maven.artifact.resolver.ArtifactResolver",
        "org.apache.maven.repository.legacy.WagonManager"
    };

    private final PlexusContainer container;

    @Inject
    public LookupExtension(PlexusContainer container) {
        this.container = container;
    }

    @Override
    public void afterProjectsRead(MavenSession session) throws MavenExecutionException {
        Properties results = new Properties();
        Thread thread = Thread.currentThread();
        ClassLoader previous = thread.getContextClassLoader();
        ClassLoader own = getClass().getClassLoader();
        thread.setContextClassLoader(own);
        try {
            for (String role : ROLES) {
                try {
                    Object component = container.lookup(role);
                    results.setProperty(role, component.getClass().getName());
                } catch (Exception | LinkageError e) {
                    results.setProperty(role, "FAIL:" + e);
                }
            }
        } finally {
            thread.setContextClassLoader(previous);
        }

        File target = new File(session.getTopLevelProject().getBuild().getDirectory());
        target.mkdirs();
        try (OutputStream out = new FileOutputStream(new File(target, "lookup.properties"))) {
            results.store(out, null);
        } catch (IOException e) {
            throw new MavenExecutionException("Cannot write lookup results", e);
        }
    }
}
