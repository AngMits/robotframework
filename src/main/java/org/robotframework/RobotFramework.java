/* Copyright 2008-2015 Nokia Networks
 * Copyright 2016-     Robot Framework Foundation
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *    https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.robotframework;

import org.graalvm.polyglot.Context;
import org.graalvm.polyglot.Value;
import org.graalvm.python.embedding.GraalPyResources;
import org.graalvm.python.embedding.VirtualFileSystem;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class RobotFramework {

    /**
     * Main runner constructor for running robot framework tests
     * @param args The tests and various arguments to be passed to the runner
     * @return the execution status as integer, to be passed to the main method
     * @throws Exception generic exception throwing
     */
    public static int run(String[] args) throws Exception {
        Path tempDir = Files.createTempDirectory("robotframework-graalpy-");

        GraalPyResources.extractVirtualFileSystemResources(
                VirtualFileSystem.create(), tempDir);

        try (Context context = Context.newBuilder("python")
                .apply(GraalPyResources.forExternalDirectory(tempDir))
                .allowNativeAccess(true)
                .allowCreateThread(true)
                .allowCreateProcess(true)
                .option("python.PosixModuleBackend", "native")
                .option("python.AllowSignalHandlers", "true")
                .build()) {

            Value runner = context.eval("python", """
                from robot import run_cli

                def execute(*args):
                    return run_cli(list(args), exit=False)

                execute
                """);

            return runner.execute((Object[]) args).asInt();
        } finally {
            deleteDirectory(tempDir);
        }
    }

    /**
     * Recursively removes the opened context as cleanup
     * @param directory the directory to clean up
     * @throws IOException throws the exception if cleanup fails
     */
    private static void deleteDirectory(Path directory) throws IOException {
        if (Files.exists(directory)) {
            try (var paths = Files.walk(directory)) {
                for (Path path : paths.sorted(
                        java.util.Comparator.reverseOrder()).toList()) {
                    Files.delete(path);
                }
            }
        }
    }

    /**
     * The typical main Java method
     * @param args execution arguments
     * @throws Exception generic exception catcher
     */
    public static void main(String[] args) throws Exception {
        System.exit(run(args));
    }
}
