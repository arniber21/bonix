package ag2583.sz684.clm357.amh445.bonix.ir;

import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedProgram;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTOptimizer;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTRenamer;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRCompUnit;
import ag2583.sz684.clm357.amh445.bonix.ir.visit.IRConstFoldVisitor;
import ag2583.sz684.clm357.amh445.bonix.lexer.Lexer;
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
    private final boolean optimize;

    public IRModuleLinker(FileController fileController, boolean optimize) {
        this.fileController = fileController;
        this.optimize = optimize;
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
            ASTNode.Program prog = (ASTNode.Program) parser.parse().value;

            TypeChecker checker = new TypeChecker(fileController);
            TypedProgram typed = checker.check(prog);
            typed = TypedASTRenamer.abiRename(
                TypedASTRenamer.alphaRename(typed), checker.getContext(), moduleName);
            if (optimize) {
                typed = TypedASTOptimizer.runAllOptimizationPasses(typed);
            }

            IRCompUnit ir = new IRGenerator(moduleName).generate(typed);
            IRCompUnit lowered = new IRLowerer().lowerCompUnit(ir);
            if (optimize) {
                lowered = (IRCompUnit) new IRConstFoldVisitor(
                    new IRNodeFactory_c()).visit(lowered);
            }
            IRCompUnit reordered = new BasicBlockOrderer().reorder(lowered);

            base = IRCompUnitBuilder.mergeInto(base, reordered, moduleName, funcOrigin);
            base = merge(base, typed.importedModules(), funcOrigin, visited);
        }
        return base;
    }
}
