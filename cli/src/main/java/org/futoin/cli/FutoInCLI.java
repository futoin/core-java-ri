/*
 * Copyright 2026-2027 FutoIn Project (https://futoin.org)
 * Copyright 2026-2027 Andrey Galkin <andrey@futoin.org>
 *
 * Licensed under the FutoIn Public License 1.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://specs.futoin.org/LICENSE.txt
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.futoin.cli;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import org.futoin.cli.generated.BuildConfig;
import org.futoin.ri.spectools.RepoCompilerRI;
import org.futoin.ri.spectools.SpecParserRI;
import org.futoin.ri.spectools.SpecToolRI;
import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Mixin;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Option;
import picocli.CommandLine.ParameterException;
import picocli.CommandLine.Parameters;
import picocli.CommandLine.ParentCommand;
import picocli.CommandLine.RunLast;

/**
 * FutoIn Command Line Interface tool implementation
 */
@Command(
        name = "futoin",
        mixinStandardHelpOptions = true,
        description = "FutoIn Core CLI tool v" + BuildConfig.PROJECT_VERSION,
        version = BuildConfig.PROJECT_VERSION)
public class FutoInCLI implements Runnable {
    /** C-tor */
    FutoInCLI() {}

    // ---

    /** List of last errors caught */
    static List<String> lastErrors;

    /**
     * Errors consumer callback for SpecTools.
     * @param errors error list
     */
    static void handleErrors(List<String> errors) {
        lastErrors = errors;
    }

    // ---

    /**
     * Mixin for spectools configuration
     */
    static class SpecToolArgs {
        /** search dirs */
        @Option(names = "--specDir", description = "set search directory for SpecTool, replacing the default")
        List<URI> specDirs;

        /** extra search dirs */
        @Option(names = "--addSpecDir", description = "add search directory for SpecTool")
        List<URI> addSpecDirs;

        /** SpecTool */
        private SpecToolRI specTool;
        /** SpecParser */
        private SpecParserRI specParser;

        /** C-tor */
        SpecToolArgs() {}

        /**
         * Create and configure SpecTools on-demand
         * @return instance of SpecTools
         */
        SpecToolRI specTool() {
            if (specTool == null) {
                specTool = new SpecToolRI(true);
                specTool.addJarProvider();
                specTool.addFileProvider();
                specTool.addHttpProvider();

                if (specDirs != null) {
                    specTool.setSpecDirs(specDirs);
                }

                if (addSpecDirs != null) {
                    addSpecDirs.forEach(specTool::addSpecDir);
                }
            }

            return specTool;
        }

        /**
         * Create SpecParser on-demand
         * @return instace of SpecParser
         */
        SpecParserRI specParser() {
            if (specParser == null) {
                specParser = new SpecParserRI(specTool());
            }

            return specParser;
        }
    }

    // ---

    /**
     * "iface" sub-command
     */
    @Command(description = "FTN3 iface tool", mixinStandardHelpOptions = true)
    static class IfaceCmd implements Runnable {
        /** C-tor */
        IfaceCmd() {}

        /** Common SpecTool options */
        @Mixin
        SpecToolArgs specToolArgs;

        /** Picocli spec */
        @CommandLine.Spec
        CommandSpec picoSpec;

        /**
         * Handle request
         */
        @Override
        public void run() {
            throw new ParameterException(picoSpec.commandLine(), "Missing required subcommand");
        }

        /**
         * "load" sub-command
         */
        @Command(description = "load spec from search spec directories", mixinStandardHelpOptions = true)
        static class Load implements Runnable {
            /** Parent */
            @ParentCommand
            IfaceCmd ifaceCmd;

            /** input spec file */
            @Parameters(
                    paramLabel = "IFACEVER",
                    arity = "1",
                    description = "'iface:ver' pair to search and load from spec directories")
            String ifacever;

            /** C-tor */
            Load() {}

            /**
             * Handle request
             */
            @Override
            public void run() {
                var iface = ifaceCmd.specToolArgs
                        .specTool()
                        .loadIface(ifacever, FutoInCLI::handleErrors)
                        .get();
                var parser = ifaceCmd.specToolArgs.specParser();
                var rawJson = parser.dump(iface, FutoInCLI::handleErrors).get();
                System.out.print(rawJson);
            }
        }

        /**
         * "parse" sub-command
         */
        @Command(description = "parse iface from raw JSON file", mixinStandardHelpOptions = true)
        static class Parse implements Runnable {
            /** Parent */
            @ParentCommand
            IfaceCmd ifaceCmd;

            /** input spec file */
            @Parameters(paramLabel = "INPUT", arity = "1", description = "Raw JSON iface file or '-' for stdin")
            Path inputIface;

            /** C-tor */
            Parse() {}

            /**
             * Handle request
             */
            @Override
            public void run() {
                try {
                    var rawJson = parse(ifaceCmd, inputIface);
                    System.out.print(rawJson);
                } catch (RuntimeException ex) {
                    throw ex;
                } catch (Exception ex) {
                    throw new RuntimeException(ex);
                }
            }

            /**
             * Common loading and validation logic
             * @param ifaceCmd IfaceCmd command instance
             * @param inputFile FIle to read JSON spec from
             * @return raw JSON
             * @throws IOException on I/O error
             */
            static String parse(IfaceCmd ifaceCmd, Path inputFile) throws IOException {
                byte[] data;

                if (inputFile.toString().equals("-")) {
                    data = System.in.readAllBytes();
                } else {
                    data = Files.readAllBytes(inputFile);
                }

                var rawJson = new String(data, StandardCharsets.UTF_8);
                var parser = ifaceCmd.specToolArgs.specParser();
                var iface = parser.parse(rawJson, FutoInCLI::handleErrors).get();

                parser.checkBackwardCompat(iface, FutoInCLI::handleErrors);

                return parser.dump(iface, FutoInCLI::handleErrors).get();
            }
        }

        /**
         * "compile" sub-command
         */
        @Command(description = "compile iface from raw json file", mixinStandardHelpOptions = true)
        static class Compile implements Runnable {
            /** Parent */
            @ParentCommand
            IfaceCmd ifaceCmd;

            /** input iface file */
            @Parameters(paramLabel = "INPUT", arity = "1", description = "Raw JSON iface file or '-' for stdin")
            Path inputIface;

            /** output iface file */
            @Parameters(
                    paramLabel = "OUTPUT",
                    arity = "1",
                    description = "Validated output JSON iface file or '-' for stdout")
            Path ouputIface;

            /** C-tor */
            Compile() {}

            /**
             * Handle request
             */
            @Override
            public void run() {
                try {
                    var dump = Parse.parse(ifaceCmd, inputIface);

                    if (ouputIface.toString().equals("-")) {
                        System.out.print(dump);
                    } else {
                        Files.writeString(ouputIface, dump);
                    }
                } catch (RuntimeException ex) {
                    throw ex;
                } catch (Exception ex) {
                    throw new RuntimeException(ex);
                }
            }
        }
    }

    // ---

    /**
     * "repo" sub-command
     */
    @Command(description = "FTN3 repo tool", mixinStandardHelpOptions = true)
    static class Repo implements Runnable {
        /** C-tor */
        Repo() {}

        /** Common SpecTool options */
        @Mixin
        SpecToolArgs specToolArgs;

        /** Picocli spec */
        @CommandLine.Spec
        CommandSpec picoSpec;

        /** repo directory */
        @Option(names = "--repoRoot", description = "Location of repository root")
        Path repoDir = Paths.get(".");

        /**
         * Handle request
         */
        @Override
        public void run() {
            throw new ParameterException(picoSpec.commandLine(), "Missing required subcommand");
        }

        /**
         * "compile" sub-command
         */
        @Command(description = "compile action from spec files", mixinStandardHelpOptions = true)
        static class Compile implements Runnable {
            /** Parent */
            @ParentCommand
            Repo repo;

            /** spec file */
            @Parameters(paramLabel = "SPECFILE", arity = "0..*", description = "Mardown spec file")
            List<Path> specFiles;

            /** C-tor */
            Compile() {}

            /**
             * Handle request
             */
            @Override
            public void run() {
                try {
                    var repoCompiler = RepoCompilerRI.create(repo.repoDir);

                    if (specFiles != null && !specFiles.isEmpty()) {
                        specFiles.forEach((sf) -> {
                            repoCompiler.compileSpec(sf, FutoInCLI::handleErrors);
                        });
                    } else {
                        repoCompiler.compileAllSpecs(FutoInCLI::handleErrors);
                    }
                } catch (RuntimeException ex) {
                    throw ex;
                } catch (Exception ex) {
                    throw new RuntimeException(ex);
                }
            }
        }

        /**
         * "validate" sub-command
         */
        @Command(description = "validation of compiled metadata in the repository", mixinStandardHelpOptions = true)
        static class Validate implements Runnable {
            /** Parent */
            @ParentCommand
            Repo repo;

            /** spec file */
            @Parameters(paramLabel = "SPECFILE", arity = "0..*", description = "Mardown spec file")
            List<Path> specFiles;

            /** C-tor */
            Validate() {}

            /**
             * Handle request
             */
            @Override
            public void run() {
                try {
                    var repoCompiler = RepoCompilerRI.create(repo.repoDir);

                    if (specFiles != null && !specFiles.isEmpty()) {
                        specFiles.forEach((sf) -> {
                            repoCompiler.validateMetaFile(sf, FutoInCLI::handleErrors);
                        });
                    } else {
                        repoCompiler.validateAllMeta(FutoInCLI::handleErrors);
                    }
                } catch (RuntimeException ex) {
                    throw ex;
                } catch (Exception ex) {
                    throw new RuntimeException(ex);
                }
            }
        }
    }

    /** Picocli spec */
    @CommandLine.Spec
    CommandSpec picoSpec;

    /**
     * Handle request
     */
    @Override
    public void run() {
        throw new ParameterException(picoSpec.commandLine(), "Missing required subcommand");
    }

    /**
     * Entry Point
     * @param args CLI arguments
     */
    public static void main(String[] args) {
        CommandLine cli = new CommandLine(new FutoInCLI())
                .addSubcommand(
                        "iface",
                        new CommandLine(new IfaceCmd())
                                .addSubcommand("load", new IfaceCmd.Load())
                                .addSubcommand("parse", new IfaceCmd.Parse())
                                .addSubcommand("compile", new IfaceCmd.Compile()))
                .addSubcommand(
                        "repo",
                        new CommandLine(new Repo())
                                .addSubcommand("compile", new Repo.Compile())
                                .addSubcommand("validate", new Repo.Validate()))
                .setStopAtPositional(true)
                .setToggleBooleanFlags(false)
                .setPosixClusteredShortOptionsAllowed(false);
        cli.setExecutionExceptionHandler((ex, cmd, res) -> {
            var cmdErr = cmd.getErr();
            var colorScheme = cmd.getColorScheme();

            if (lastErrors != null && !lastErrors.isEmpty()) {
                lastErrors.forEach(v -> cmdErr.println(colorScheme.errorText(v)));
            } else if (ex.getMessage() != null) {
                cmdErr.println(colorScheme.errorText(ex.getMessage()));
                cmdErr.println();
                ex.printStackTrace(cmdErr);
            } else {
                ex.printStackTrace(cmdErr);
            }

            return 2;
        });
        cli.setExecutionStrategy(new RunLast()).execute(args);
    }
}
