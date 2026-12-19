/* Copyright 2008-2015 Nokia Networks
 * Copyright 2016-     Robot Framework Foundation
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *    http://www.apache.org/licenses/LICENSE-2.0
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

import java.nio.file.Files;
import java.nio.file.Path;

public class RobotFramework {

    public static int run(String[] args) throws Exception {

        Path resources = Files.createTempDirectory("robotframework-graalpy-");

        VirtualFileSystem vfs = VirtualFileSystem.create();
        GraalPyResources.extractVirtualFileSystemResources(vfs, resources);

        try (Context context = GraalPyResources.contextBuilder(resources)
                .allowNativeAccess(true)
                .allowCreateThread(true)
                .allowCreateProcess(true)
                .option("python.AllowSignalHandlers", "true")
                .option("python.PosixModuleBackend", "native")
                .build()) {

            Value runner = context.eval("python", """
                from robot import run_cli

                def execute(*args):
                    return run_cli(list(args), exit=False)

                execute
                """);

            return runner.execute((Object[]) args).asInt();
        }
    }

    public static void main(String[] args) throws Exception {
        System.exit(run(args));
    }
}
