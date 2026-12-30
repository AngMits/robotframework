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
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class RobotFramework {

    private static final Context sharedContext;

    static {
        try {
            Path tempDir = Files.createTempDirectory("robotframework-graalpy-");
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                RobotFramework.deleteDirectory(tempDir);
            }));
            GraalPyResources.extractVirtualFileSystemResources(
                    VirtualFileSystem.create(), tempDir);

            sharedContext = Context.newBuilder("python")
                    .apply(GraalPyResources.forExternalDirectory(tempDir))
                    .allowAllAccess(true)
                    .allowNativeAccess(true)
                    .allowCreateThread(true)
                    .allowCreateProcess(true)
                    .option("python.PosixModuleBackend", "native")
                    .option("python.AllowSignalHandlers", "true")
                    .option("python.IsolateNativeModules", "false") // Explicitly disable isolation
                    .build();

            // Preload the runner
            Value executeFunction = sharedContext.eval("python", """
                    def execute(*args):
                        args = list(args)
                        if not args:
                            return 1

                        command = args[0]
                
                        if command == 'rebot':
                            from robot.rebot import rebot_cli
                            return rebot_cli(args[1:], exit=False)
                        elif command == 'libdoc':
                            from robot.libdoc import libdoc_cli
                            return libdoc_cli(args[1:], exit=False)
                        elif command == 'testdoc':
                            from robot.testdoc import TestDoc
                            return TestDoc().execute_cli(args[1:], exit=False)
                        elif command == 'run' or command.startswith('-'):
                            from robot.run import run_cli
                            return run_cli(args, exit=False)
                        else:
                            from robot.run import run_cli
                            return run_cli(args, exit=False)
                    execute
                    """);

            // Explicitly put the 'execute' function into the polyglot bindings
            sharedContext.getPolyglotBindings().putMember("execute", executeFunction);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to setup GraalPy", e);
        }
    }

    /**
     * Recursively removes the opened context as cleanup
     * @param directory the directory to clean up
     */
    private static void deleteDirectory(Path directory) {
        if (Files.exists(directory)) {
            try (var paths = Files.walk(directory)) {
                for (Path path : paths.sorted(
                        java.util.Comparator.reverseOrder()).toList()) {
                    Files.delete(path);
                }
            } catch (IOException ignored) {
            }
        }
    }

    /**
     * Main runner constructor for running robot framework tests
     * @param args The tests and various arguments to be passed to the runner
     * @return the execution status as integer, to be passed to the main method
     */
    public static int run(String[] args) {
        Value runner = sharedContext.getPolyglotBindings().getMember("execute");
        return runner.execute((Object[]) args).asInt();
    }

    /**
     * The typical main Java method
     * @param args execution arguments
     */
    public static void main(String[] args) {
        System.exit(run(args));
    }
}
