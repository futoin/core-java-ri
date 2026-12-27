/*
 * Copyright 2026 FutoIn Project (https://futoin.org)
 * Copyright 2026 Andrey Galkin <andrey@futoin.org>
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

package org.futoin.ri.spectools;

import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import gg.jte.CodeResolver;
import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
import gg.jte.resolve.DirectoryCodeResolver;
import gg.jte.resolve.ResourceCodeResolver;
import java.io.CharArrayWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.text.MessageFormat;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.function.Consumer;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import org.commonmark.parser.Parser;
import org.commonmark.renderer.html.HtmlRenderer;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.core.StreamWriteFeature;
import tools.jackson.core.json.JsonFactory;
import tools.jackson.core.json.JsonReadFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;
import tools.jackson.dataformat.yaml.YAMLAnchorReplayingFactory;
import tools.jackson.dataformat.yaml.YAMLMapper;

/**
 * Spec repository compiler utilities.
 *
 * The repository must have a layout mandated by FTN3 spec with additional
 * features support by this tool.
 * <pre>
 *  draft/
 *      meta/ - output for compile spec metadata
 *      preview/ - output for generated HTML
 *      some_spec_file.md
 *      some_other_file.rst
 *  final/
 *      .. same as the draft one
 *  templates/
 *    spec-tpl.html - HTML template to use for the generated output
 * </pre>
 */
public final class RepoCompilerRI implements AutoCloseable {
    /**
     * Represents index item for templates
     * @param title Spec title
     * @param filename HTML file name
     */
    public static record IndexItem(String title, String filename) {}

    /** JUL */
    private final Logger LOGGER = Logger.getLogger(RepoCompilerRI.class.getName());

    /** Markdown spec extension */
    private static final String MD_EXT = ".md";

    /** HTML extension */
    private static final String HTML_EXT = ".html";

    /** FTN3 Iface extension */
    private static final String IFACE_EXT = "-iface.json";

    /** JSON Schema extension */
    private static final String SCHEMA_EXT = "-schema.json";

    /** Placeholder for the current spec version auto-replace */
    private static final String VER_PLACEHOLDER = "{ver}";

    /** Template folder for overrides */
    private static final String TPL_DIR = "tpl";

    /** HTML template for spec rendering */
    private static final String SPEC_TPL = "spec.jte";

    /** HTML template for defailt sub-tree preview index rendering */
    private static final String INDEX_TPL = "index.jte";

    /** HTML template for default main index rendering */
    private static final String MAIN_TPL = "main.jte";

    /** Repository root path */
    private Path repoRoot;

    /** output errors */
    private List<String> outErrors;

    /** error context */
    private final ArrayDeque<String> context = new ArrayDeque<>();

    /** spec loader */
    private final SpecToolRI specTool = new SpecToolRI(true);

    /** spec parser */
    private final SpecParserRI specParser = new SpecParserRI(specTool);

    /** Relaxed JSON factory */
    private final JsonFactory relaxedJsonFactory = JsonFactory.builder()
            .enable(JsonReadFeature.ALLOW_JAVA_COMMENTS)
            .enable(JsonReadFeature.ALLOW_TRAILING_COMMA)
            .enable(JsonReadFeature.ALLOW_UNQUOTED_PROPERTY_NAMES)
            .enable(JsonReadFeature.ALLOW_YAML_COMMENTS)
            .enable(StreamReadFeature.INCLUDE_SOURCE_IN_LOCATION)
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .enable(StreamWriteFeature.WRITE_BIGDECIMAL_AS_PLAIN)
            .build();

    /** Relaxed JSON mapper */
    private final JsonMapper relaxedJsonMapper = new JsonMapper(relaxedJsonFactory);

    /** YAML mapper */
    private final YAMLMapper yamlMapper = new YAMLMapper(new YAMLAnchorReplayingFactory());

    /** A temporary folder for JTE compiled classes */
    private final Path jteTmpClassesPath;

    /** HTML rendering engine */
    private final TemplateEngine tplEngine;

    /** list of rendered files under sub-tree */
    private List<IndexItem> subTreeList = null;

    /**
     * C-tor
     * @param repoRoot root of the specs repo to compile.
     * @hidden
     */
    private RepoCompilerRI(Path repoRoot) {
        this.repoRoot = repoRoot;

        specTool.addFileProvider();
        specTool.addSpecDir(repoRoot.toUri());

        var repoTplDir = repoRoot.resolve(TPL_DIR);
        CodeResolver resolver;
        String tplLocation;

        if (Files.isDirectory(repoTplDir)) {
            resolver = new DirectoryCodeResolver(repoTplDir);
            tplLocation = repoTplDir.toString();
            LOGGER.fine(String.format("Using repo template folder: '%s'", tplLocation));
        } else {
            var cl = getClass().getClassLoader();
            resolver = new ResourceCodeResolver("org/futoin/ri/spectools/tpl", cl);
            tplLocation = String.format("loader of '%s'", getClass());
            LOGGER.fine(String.format("Using %s", tplLocation));
        }

        for (var t : List.of(SPEC_TPL, INDEX_TPL, MAIN_TPL)) {
            if (!resolver.exists(t)) {
                var errMsg = String.format("Template '%s' is not available at '%s'", t, tplLocation);
                LOGGER.severe(errMsg);
                throw new RuntimeException(errMsg);
            }
        }

        try {
            jteTmpClassesPath = Files.createTempDirectory("jte-classes");
        } catch (Throwable ex) {
            addException(ex);
            throw new RuntimeException(ex);
        }
        tplEngine = TemplateEngine.create(resolver, jteTmpClassesPath, ContentType.Html);
    }

    public void close() throws IOException {
        if (jteTmpClassesPath != null) {
            Files.walkFileTree(jteTmpClassesPath, new SimpleFileVisitor<Path>() {
                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                    Files.delete(file);
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult postVisitDirectory(Path dir, IOException e) throws IOException {
                    if (e == null) {
                        Files.delete(dir);
                        return FileVisitResult.CONTINUE;
                    } else {
                        throw e;
                    }
                }
            });
        }
    }

    /**
     * Prepare the parser for new operation
     */
    private void reset() {
        outErrors = new ArrayList<>();
        context.clear();
        context.add("repo");
    }

    /**
     * Create a new instance of FutoIn Spec repository compiler.
     * @param repoRoot root of the specs repo to compile.
     * @return instance
     */
    public static RepoCompilerRI create(Path repoRoot) {
        return new RepoCompilerRI(repoRoot);
    }

    /**
     * Push error context.
     * @param part context short description
     */
    private void pushContext(String part) {
        context.addLast(part);
    }

    /**
     * Pop error context.
     */
    private void popContext() {
        context.removeLast();
    }

    /**
     * Add error to the output.
     * @param err message, including formatters
     * @param args optional formatting arguments
     */
    private void addError(String err, Object... args) {
        err = MessageFormat.format(err, args);
        err = MessageFormat.format("{0}: {1}", String.join(":", context), err);
        outErrors.add(err);
        LOGGER.severe(err);
    }

    /**
     * Add error to the output.
     * @param ex exception
     */
    private void addException(Throwable ex) {
        var msg = ex.getMessage();
        if (msg == null) {
            msg = ex.toString();
        }
        addError("{0}", msg);
        // ex.printStackTrace();
    }

    /**
     * Add trace to the logger.
     * @param msg message, including formatters
     * @param args optional formatting arguments
     */
    private void trace(String msg, Object... args) {
        msg = MessageFormat.format(msg, args);
        LOGGER.fine(msg);
    }

    /**
     * Compile all updated by time specs files in the repository.
     * @param onErrors callback to report human-readable errors.
     * @return true if not errors are found
     */
    public boolean compileAllSpecs(Consumer<List<String>> onErrors) {
        reset();

        LOGGER.info(String.format("Compiling spec repository: %s", repoRoot));

        try {
            if (!Files.isDirectory(repoRoot)) {
                throw new IllegalArgumentException("Repository root does not exist");
            }

            for (var subname : new String[] {"final", "draft"}) {
                var subpath = repoRoot.resolve(subname);

                if (!Files.exists(subpath)) {
                    addError("''{0}'' tree is missing", subname);
                    continue;
                }

                if (!Files.isDirectory(subpath)) {
                    addError("''{0}'' is not a directory", subname);
                    continue;
                }

                subTreeList = new ArrayList<>();
                var state = new Object() {
                    String indexFile = "index" + MD_EXT;
                    boolean customIndex = false;
                };

                try (var stream = Files.list(subpath)) {
                    stream.sorted().forEachOrdered(fName -> {
                        var fNameStr = fName.toString();
                        if (fNameStr.endsWith(MD_EXT)) {
                            compileSpec(fName);

                            if (fNameStr.equals(state.indexFile)) {
                                state.customIndex = true;
                            }
                        }
                    });
                }

                if (!state.customIndex) {
                    var params = new HashMap<String, Object>();
                    params.put("type", subname.equals("draft") ? "Draft" : "Final");
                    params.put("items", subTreeList);
                    var tplOut = new StringOutput();
                    tplEngine.render(INDEX_TPL, params, tplOut);
                    var content = tplOut.toString();

                    var previewDir = subpath.resolve("preview");
                    Files.createDirectories(previewDir);
                    Files.write(previewDir.resolve("index.html"), content.getBytes(StandardCharsets.UTF_8));
                }
            }

            {
                var tplOut = new StringOutput();
                tplEngine.render(MAIN_TPL, null, tplOut);
                var content = tplOut.toString();

                Files.write(repoRoot.resolve("index.html"), content.getBytes(StandardCharsets.UTF_8));
            }

            return outErrors.isEmpty();
        } catch (Throwable ex) {
            addException(ex);
        } finally {
            if ((onErrors != null) && !outErrors.isEmpty()) {
                onErrors.accept(outErrors);
            }

            outErrors = null;
            subTreeList = null;
        }

        return false;
    }

    /**
     * Compile all updated by time specs files in the repository.
     * @param specFile under the repository
     * @param onErrors callback to report human-readable errors.
     * @return true if not errors are found
     */
    public boolean compileSpec(Path specFile, Consumer<List<String>> onErrors) {
        reset();

        try {
            compileSpec(specFile);

            return outErrors.isEmpty();
        } catch (Throwable ex) {
            addException(ex);
        } finally {
            if ((onErrors != null) && !outErrors.isEmpty()) {
                onErrors.accept(outErrors);
            }

            outErrors = null;
        }

        return false;
    }

    /**
     * Compile specific spec/
     * @param specFile under the repository
     */
    private void compileSpec(Path specFile) {
        pushContext(repoRoot.relativize(specFile).toString());

        LOGGER.info(String.format("Checking spec: %s", specFile));

        final var metaDir = specFile.resolveSibling(Paths.get("meta"));
        final var previewDir = specFile.resolveSibling(Paths.get("preview"));

        final var IFACE_START = "`Iface{`";
        final var IFACE_END = "`}Iface`";
        final var SCHEMA_START = "`Schema";
        final var SCHEMA_END = "`}Schema`";
        final var SPEC_END = "=END OF SPEC=";
        final var verRe = Pattern.compile("^Version:\\s+(?<ver>[0-9]+\\.[0-9]+)(?:[A-Za-z][A-Za-z0-9_-]*)?\\s*$");
        final var schemaRe = Pattern.compile("^`Schema\\((?<name>[a-z0-9\\-_]+)\\)\\{`\\s*$");
        final var linkFixerRe = Pattern.compile("(\\./[a-zA-Z0-9_-]+)\\.md(\\s|\\))");

        List<String> specLines = new ArrayList<>();
        String schemaName = null;
        List<String> schemaLines = null;
        List<String> ifaceLines = null;
        String title = null;
        String version = null;
        var lineNum = 0;
        var isHeader = true;
        var specEnd = false;

        try {
            for (var line : Files.readAllLines(specFile)) {
                ++lineNum;

                if (isHeader) {
                    if (line.isEmpty()) {
                        if (version == null) {
                            addError("found spec header end without Version tag.");
                            return;
                        }

                        isHeader = false;
                    } else {
                        var m = verRe.matcher(line);

                        if (m.matches()) {
                            version = m.group("ver");
                            trace("Found spec version {0}", version);
                        } else if (title == null) {
                            // skip <pre>
                            if (!line.startsWith("<")) {
                                title = line;
                            }
                        }
                    }
                }

                if (specEnd && !line.isEmpty()) {
                    trace("Content after spec end at line {0}", lineNum);
                }

                if (line.equals(IFACE_START)) {
                    if (ifaceLines != null) {
                        addError("new iface tag in the middle of existing at line {0}", lineNum);
                        return;
                    }

                    trace("Found iface start at line {0}", lineNum);
                    ifaceLines = new ArrayList<>();
                    continue;
                } else if (line.equals(IFACE_END)) {
                    if (ifaceLines == null) {
                        addError("iface end tag without start tag line {0}", lineNum);
                        return;
                    }

                    trace("Found iface end at line {0}", lineNum);
                    processIface(metaDir, version, String.join("\n", ifaceLines));
                    ifaceLines = null;
                    continue;
                } else if (line.startsWith(SCHEMA_START)) {
                    if (schemaLines != null) {
                        addError("new schema tag in the middle of existing at line {0}", lineNum);
                        return;
                    }

                    var m = schemaRe.matcher(line);
                    if (m.matches()) {
                        trace("Found iface start at line {0}", lineNum);
                        schemaName = m.group("name");
                        schemaLines = new ArrayList<>();
                        continue;
                    } else {
                        addError("invalid schema start tag at line {0}", lineNum);
                        return;
                    }
                } else if (line.equals(SCHEMA_END)) {
                    if (schemaLines == null) {
                        addError("schema end tag without start tag line {0}", lineNum);
                        return;
                    }

                    trace("Found iface end at line {0}", lineNum);
                    processSchema(metaDir, schemaName, version, String.join("\n", schemaLines));
                    schemaLines = null;
                    continue;
                }

                if (schemaLines != null) {
                    schemaLines.add(line);
                } else if (ifaceLines != null) {
                    ifaceLines.add(line);
                } else {
                    line = linkFixerRe.matcher(line).replaceAll("$1.html$2");
                }

                specLines.add(line);

                if (line.equals(SPEC_END)) {
                    trace("Found spec end at line {0}", lineNum);
                    specEnd = true;
                }
            }

            if (!specEnd) {
                addError("spec end not found: ''{0}''", SPEC_END);
                return;
            }

            String content = String.join("\n", specLines);
            var fileName = specFile.getFileName();
            assert (fileName != null);

            content = processMarkdown(content);

            // ---
            var parentName = specFile.getParent();
            assert (parentName != null);
            parentName = parentName.getFileName();
            assert (parentName != null);
            var treeType = parentName.toString().equals("draft") ? "Draft" : "Final";

            // ---
            {
                var params = new HashMap<String, Object>();
                params.put("title", title);
                params.put("version", version);
                params.put("content", content);
                params.put("specfile", fileName);
                params.put("type", treeType);
                var tplOut = new StringOutput();
                tplEngine.render(SPEC_TPL, params, tplOut);
                content = tplOut.toString();
            }

            // ---
            fileName = Paths.get(fileName.toString().replaceAll("\\.[a-zA-Z0-9]+$", HTML_EXT));
            writeFile(previewDir, fileName, version, content);

            if (subTreeList != null) {
                subTreeList.add(
                        new IndexItem(String.format("%s — v%s %s", title, version, treeType), fileName.toString()));
            }
        } catch (Throwable ex) {
            addException(ex);
        } finally {
            popContext();
        }
    }

    /**
     * Process iface spec JSON or YAML
     * @param metaDir meta directory location
     * @param version spec version
     * @param raw iface spec
     * @throws Exception on IO errors
     */
    private void processIface(Path metaDir, String version, String raw) throws Exception {
        JsonNode tree;

        try {
            tree = relaxedJsonMapper.readTree(raw);
        } catch (Exception jsonEx) {
            try {
                tree = yamlMapper.readTree(raw);
            } catch (Exception yamlEx) {
                addError("failed to parse either as JSON or YAML");
                addException(jsonEx);
                addException(yamlEx);
                return;
            }
        }

        String ifaceName;

        if (tree instanceof ObjectNode ifaceSpec) {
            var ifaceNode = ifaceSpec.get("iface");

            if (ifaceNode == null) {
                addError("missing ''iface'' name");
                return;
            }

            ifaceName = ifaceNode.asString();

            ifaceSpec.put("version", version);
            var inherit = ifaceSpec.get("inherit");

            if (inherit != null) {
                ifaceSpec.put("inherit", inherit.asString().replace(VER_PLACEHOLDER, version));
            }

            var imports = ifaceSpec.get("imports");

            if (imports instanceof ArrayNode importsArray) {
                for (int i = 0, c = importsArray.size(); i < c; ++i) {
                    importsArray.set(i, importsArray.get(i).asString().replace(VER_PLACEHOLDER, version));
                }
            }
        } else {
            addError("invalid iface spec semantics");
            return;
        }

        try (var buf = new CharArrayWriter();
                var g = relaxedJsonFactory.createGenerator(SpecParserRI.getObjectWriteContext(true), buf)) {
            relaxedJsonMapper.writeTree(g, tree);
            g.flush();
            raw = buf.toString();
        }

        var iface = specParser
                .parse(raw, (errors) -> errors.forEach(err -> addError("{0}", err)))
                .orElse(null);

        if (iface == null) {
            return;
        }

        var content = specParser
                .dump(iface, (errors) -> errors.forEach(err -> addError("{0}", err)))
                .orElse(null);

        if (content == null) {
            return;
        }

        var fileName = Paths.get(ifaceName + IFACE_EXT);
        writeFile(metaDir, fileName, version, content);
    }

    /**
     * Process iface spec JSON
     * @param metaDir meta directory location
     * @param schemaName schema name
     * @param version spec version
     * @param json raw schema
     * @throws Exception on IO errors
     */
    private void processSchema(Path metaDir, String schemaName, String version, String json) throws Exception {
        var fileName = Paths.get(schemaName + SCHEMA_EXT);
        var tree = relaxedJsonMapper.readTree(json);

        // Check schema itself
        // TODO

        // Try initialize the schema
        var schemaRegistry = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12);
        var schema = schemaRegistry.getSchema(tree);
        schema.initializeValidators();

        // Write out
        try (var buf = new CharArrayWriter();
                var g = relaxedJsonFactory.createGenerator(SpecParserRI.getObjectWriteContext(true), buf)) {
            relaxedJsonMapper.writeTree(g, tree);
            g.flush();
            var content = buf.toString();
            writeFile(metaDir, fileName, version, content);
        }
    }

    /** Markdown parser */
    private Parser mdParser = Parser.builder().build();
    /** Markdown renderer */
    private HtmlRenderer mdRenderer = HtmlRenderer.builder().build();

    /**
     * Process Markdown spec
     * @param raw spec
     * @return HTML
     * @throws Exception on IO errors
     */
    private String processMarkdown(String raw) throws Exception {
        return mdRenderer.render(mdParser.parse(raw));
    }

    /**
     * Write file with required symlinks
     * @param targetDir target directory
     * @param baseName base file name without versions
     * @param version FTN3 semantic version
     * @param content file content
     * @throws Exception on IO errors
     */
    private void writeFile(Path targetDir, Path baseName, String version, String content) throws Exception {
        var major = version.split("\\.")[0];
        var fullName = Paths.get(
                baseName.toString().replaceFirst("((?:-[a-z]+)?\\.[a-z]+)$", String.format("-%s%s", version, "$1")));
        var majorName = Paths.get(
                baseName.toString().replaceFirst("((?:-[a-z]+)?\\.[a-z]+)$", String.format("-%s%s", major, "$1")));

        var majorTarget = targetDir.resolve(majorName);
        var baseTarget = targetDir.resolve(baseName);

        Files.createDirectories(targetDir);
        Files.write(targetDir.resolve(fullName), content.getBytes(StandardCharsets.UTF_8));

        Files.deleteIfExists(majorTarget);
        Files.createSymbolicLink(majorTarget, fullName);
        Files.deleteIfExists(baseTarget);
        Files.createSymbolicLink(baseTarget, majorName);
    }
}
