package ag2583.sz684.clm357.amh445.bonix.ir;

import ag2583.sz684.clm357.amh445.bonix.exceptions.DuplicateFunctionException;
import ag2583.sz684.clm357.amh445.bonix.exceptions.DuplicateGlobalException;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRCompUnit;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRData;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRFuncDecl;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Builder for incrementally constructing an immutable {@link IRCompUnit} record.
 * Since records are immutable, this builder accumulates functions, ctors, and data
 * during IR generation and produces the final IRCompUnit via {@link #build()}.
 */
public class IRCompUnitBuilder {
    private final String name;
    private final LinkedHashMap<String, IRFuncDecl> functions = new LinkedHashMap<>();
    private final List<String> ctors = new ArrayList<>();
    private final LinkedHashMap<String, IRData> dataMap = new LinkedHashMap<>();

    public IRCompUnitBuilder(String name) {
        this.name = name;
    }

    public String name() {
        return name;
    }

    public void addFunc(IRFuncDecl func) {
        functions.put(func.name(), func);
    }

    public void addCtor(String name) {
        ctors.add(name);
    }

    public void addData(IRData data) {
        dataMap.put(data.name(), data);
    }

    public IRCompUnit build() {
        return new IRCompUnit(name, Map.copyOf(functions), List.copyOf(ctors), Map.copyOf(dataMap));
    }

    /**
     * Returns a new {@link IRCompUnit} identical to {@code unit} but with {@code func} added.
     */
    public static IRCompUnit withFunction(IRCompUnit unit, IRFuncDecl func) {
        IRCompUnitBuilder b = new IRCompUnitBuilder(unit.name());
        unit.functions().values().forEach(b::addFunc);
        unit.ctors().forEach(b::addCtor);
        unit.dataMap().values().forEach(b::addData);
        b.addFunc(func);
        return b.build();
    }

    /**
     * Merges {@code other} into {@code base}, tracking function origins for conflict detection.
     *
     * <p>If a function from {@code otherModule} already exists in {@code base} under the same
     * ABI name but was originally contributed by a <em>different</em> module, a
     * {@link DuplicateFunctionException} is thrown. If the origin is the same module (e.g. two
     * files both {@code use io}), the duplicate is silently skipped since it is identical.
     *
     * @param base        the accumulator compilation unit
     * @param other       the compilation unit being merged in
     * @param otherModule the source module name for {@code other} (used in error messages)
     * @param funcOrigin  mutable map from ABI function name to the module that first contributed
     *                    it; updated in-place as new functions are added
     * @return a new {@link IRCompUnit} containing the merged result
     * @throws DuplicateFunctionException if two distinct modules define the same function
     */
    public static IRCompUnit mergeInto(IRCompUnit base, IRCompUnit other,
                                       String otherModule, Map<String, String> funcOrigin) {
        IRCompUnitBuilder b = new IRCompUnitBuilder(base.name());
        base.functions().values().forEach(b::addFunc);
        base.ctors().forEach(b::addCtor);
        base.dataMap().values().forEach(b::addData);

        for (IRFuncDecl func : other.functions().values()) {
            String existingOrigin = funcOrigin.get(func.name());
            if (existingOrigin == null) {
                b.addFunc(func);
                funcOrigin.put(func.name(), otherModule);
            } else if (!existingOrigin.equals(otherModule)) {
                throw new DuplicateFunctionException(func.name(), existingOrigin, otherModule);
            }
            // Same origin already present — skip.
        }

        for (IRData data : other.dataMap().values()) {
            if (base.dataMap().containsKey(data.name())) {
                throw new DuplicateGlobalException(data.name(), otherModule);
            }
            b.addData(data);
        }

        for (String ctor : other.ctors()) {
            if (base.ctors().contains(ctor)) {
                throw new DuplicateGlobalException(ctor, otherModule);
            }
            b.addCtor(ctor);
        }

        return b.build();
    }
}
