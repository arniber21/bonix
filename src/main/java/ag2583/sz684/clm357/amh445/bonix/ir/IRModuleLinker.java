package ag2583.sz684.clm357.amh445.bonix.ir;

import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedProgram;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTOptimizer;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTRenamer;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRCompUnit;
import ag2583.sz684.clm357.amh445.bonix.ir.visit.IRConstFoldVisitor;
import ag2583.sz684.clm357.amh445.bonix.lexer.Lexer;
import ag2583.sz684.clm357.amh445.bonix.optimization.OptimizationConfig;
import ag2583.sz684.clm357.amh445.bonix.parser.Parser;
import ag2583.sz684.clm357.amh445.bonix.types.TypeChecker;
import ag2583.sz684.clm357.amh445.util.FileController;
import ag2583.sz684.clm357.amh445.util.maybe.Maybe;

import java.io.StringReader;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Recursively compiles source modules referenced by {@code use} statements and
 * merges their IR into a base compilation unit.
 *
 * <p>Library-only modules (those with a {@code .eti} interface but no {@code .eta}
 * source file) are skipped — their implementations are provided by the IR simulator.
 *
 * <p>If two distinct source modules define a function with the same ABI name a
 * {@link ag2583.sz684.clm357.amh445.bonix.exceptions.DuplicateFunctionException} is thrown.
 * Modules reachable via multiple import paths are compiled only once.
 */
public final class IRModuleLinker {

    private final FileController fileController;
    private final OptimizationConfig optimizationConfig;

    public IRModuleLinker(FileController fileController, boolean optimize) {
        this(fileController, optimize ? OptimizationConfig.allEnabled() : OptimizationConfig.disabled());
    }

    public IRModuleLinker(FileController fileController, OptimizationConfig optimizationConfig) {
        this.fileController = fileController;
        this.optimizationConfig = optimizationConfig;
    }

    /**
     * Merges all transitively imported source modules into {@code base}.
     *
     * @param base            accumulator IR unit (already contains the entry-point file's IR)
     * @param importedModules module names from the entry-point's {@code use} statements
     * @param funcOrigin      mutable map from ABI function name to the module that first
     *                        contributed it; must be pre-seeded with the entry-point's own
     *                        functions (keyed under {@code ""}) before calling
     * @return updated IR unit with all source modules merged in
     */
    public IRCompUnit link(IRCompUnit base, List<String> importedModules,
                           Map<String, String> funcOrigin) throws Exception {
        return merge(base, importedModules, funcOrigin, new HashSet<>());
    }

    public IRCompUnit link(IRCompUnit base, List<String> importedModules,
                           Map<String, String> funcOrigin, String selfModule) throws Exception {
        Set<String> visited = new HashSet<>();
        if (selfModule != null) visited.add(selfModule);
        return merge(base, importedModules, funcOrigin, visited);
    }

    private IRCompUnit merge(IRCompUnit base, List<String> modules,
                             Map<String, String> funcOrigin,
                             Set<String> visited) throws Exception {
        for (String moduleName : modules) {
            if (!visited.add(moduleName)) {
                continue;
            }
            Maybe<Path> sourcePath = fileController.resolveSourceModuleFile(moduleName);
            if (!sourcePath.isPresent()) {
                continue; // library module — implementation handled by the simulator
            }

            String src = fileController.readString(sourcePath.orElse(null)).orElse(null);
            if (src == null) {
                continue;
            }

            Lexer lexer = new Lexer(new StringReader(src));
            Parser parser = new Parser(lexer);
            ASTNode.Program prog = parseAsProgram(parser, moduleName);

            TypeChecker checker = new TypeChecker(fileController);
            checker.setSelfModuleName(moduleName);
            TypedProgram typed = checker.check(prog);
            checker.validateAgainstRhoInterface(moduleName, typed);
            typed = TypedASTRenamer.abiRename(
                TypedASTRenamer.alphaRename(typed), checker.getContext(), moduleName);
            if (optimizationConfig.frontendAstPhaseEnabled()) {
                typed = TypedASTOptimizer.runAllOptimizationPasses(typed);
            }

            IRGenerator gen = new IRGenerator(moduleName);
            IRCompUnit ir = gen.generate(typed);
            for (Map.Entry<String, Integer> e :
                    checker.getInterfacePrefixRecords(moduleName, typed).entrySet()) {
                ir = IRCompUnitBuilder.withFunction(
                    ir, gen.generateBridgeConstructor(e.getKey(), e.getValue()));
            }
            IRCompUnit lowered = new IRLowerer().lowerCompUnit(ir);
            if (optimizationConfig.loweredIrCleanupEnabled()) {
                lowered = (IRCompUnit) new IRConstFoldVisitor(
                    new IRNodeFactory_c()).visit(lowered);
            }
            IRCompUnit reordered = new BasicBlockOrderer().reorder(lowered);

            base = IRCompUnitBuilder.mergeInto(base, reordered, moduleName, funcOrigin);
            base = merge(base, typed.importedModules(), funcOrigin, visited);
        }
        return base;
    }

    /**
     * Parses the next compilation unit from {@code parser} as a {@link ASTNode.Program}.
     * If the file contains only record definitions (no function bodies) the parser
     * may produce an {@link ASTNode.Interface} node instead; in that case the record
     * definitions are wrapped in a synthetic {@code Program} with no use-statements.
     */
    private static ASTNode.Program parseAsProgram(Parser parser, String moduleName)
            throws Exception {
        Object value = parser.parse().value;
        if (value instanceof ASTNode.Program p) {
            return p;
        }
        if (value instanceof ASTNode.Interface iface) {
            return new ASTNode.Program(
                List.of(),
                iface.recordDefinitions().stream().map(r -> (ASTNode) r).toList());
        }
        throw new IllegalStateException(
            "Unexpected parse result for module '" + moduleName + "': " + value);
    }
}
