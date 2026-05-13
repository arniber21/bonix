# Programming Assignment 6: $\rho$ and Bakeoff

## Metadata

Authors: Arnab Ghosh (ag2583), Adam Hoskin (amh445), Cam Mazzacane (clm357),
Shawn Zou (sz684).

### Tech Stack:

- Language: Java 25
- Build Tool: Gradle
- Containerization: Docker
- Lexer Generator: JFlex
- CLI Library: PicoCLI

### Running the Program:

#### Using Gradle (preferred)

On your local machine, ensure Java 25 is installed. In our directory, run the
./etac-build script. This script runs ./gradlew installDist. Afterward, you can
run the compiler using ./etac. This binary is copied from
/build/install/etac/bin/etac. To run the generated programs, use the linketa
script. Using the test harness is also recommended.

#### CLI flag semantics

- **`-sourcepath <path>`**: specifies the search root for *imported* modules only. When `foo.rh`
  contains `use bar`, the compiler looks for `bar.rh` and `bar.ri` under the `-sourcepath`
  directory. The explicitly named source file on the command line is always resolved relative to
  the current working directory, not `-sourcepath`.
- **`-d <path>`**: directory where generated `.s` assembly files are placed. The assembly file is
  named after the source file's basename (no subdirectory nesting under `-d`).
- **`-D <path>`**: directory where diagnostic files (`.lexed`, `.parsed`, `.typed`, `.ir`) are
  placed. Debug output for `--optir` and `--optcfg` also goes here, using the naming convention
  `<basename>_<phase>.ir` and `<basename>_<funcname>_<phase>.dot` respectively.
- **`--optir <phase>`** / **`--optcfg <phase>`**: emit a snapshot of the IR (or per-function CFG
  as Graphviz `.dot`) after the named optimization phase. Multiple phases can be requested by
  repeating the flag.

#### CLI compliance

The table below maps the PA6-relevant CLI surface to its implementation
wiring point:

| Flag                 | Wired in                                                             | Effect                                        |
|----------------------|----------------------------------------------------------------------|-----------------------------------------------|
| `-L` / `--lex`       | `CliController.determineTargetStage` → `CompilerPipeline.compileStaged(..., Stage.LEX, ...)`       | write `.lexed` token dump to `-D`             |
| `-P` / `--parse`     | `CliController.determineTargetStage` → `CompilerPipeline.compileStaged(..., Stage.PARSE, ...)`     | write `.parsed` pretty-printed AST            |
| `-T` / `--typecheck` | `CliController.determineTargetStage` → `CompilerPipeline.compileStaged(..., Stage.TYPECHECK, ...)` | write `.typed` or error                       |
| `--irgen`            | `CliController.determineTargetStage` → `CompilerPipeline.compileStaged(..., Stage.IRGEN, ...)`     | write `.ir` IR dump                           |
| `--irrun`            | `CliController.runPipeline` → `CompilerPipeline.compileFrontend` → `CompilerPipeline.execute`       | interpret generated IR and print program output |
| `--help`             | PicoCLI `mixinStandardHelpOptions`                                   | print usage synopsis and exit                 |
| `-D <path>`          | `CliOptions.diagnosticDir`                                           | root for all diagnostic/debug output          |
| `-d <path>`          | `CliOptions.assemblyDir`                                             | root for `.s` assembly output                 |
| `-sourcepath <path>` | `CliOptions.sourcePath` → `IRModuleLinker`                           | search root for imported `.rh`/`.ri`          |
| `-libpath <path>`    | `CliOptions.libPath` → `FileControllerImpl`                          | search root for `.eti` / `.ri` interface files |
| `-target <os>`       | `CliOptions.target`                                                  | validate accepted target name; default `linux` |
| `-O`                 | `CliOptions` → `OptimizationConfig.disabled()`                       | disable all optimizations                     |
| `-O<name>`           | `CliOptions` → `OptimizationRegistry.find(name)` → `Builder.withOpt` | enable named optimization                     |
| `--report-opts`      | `CliOptions` → `OptimizationRegistry.implemented()`                  | list implemented opts and exit                |
| `--optir <phase>`    | `CliController.CliStageListener.onOptimizationPhase`                 | write `<basename>_<phase>.ir` to `-D`         |
| `--optcfg <phase>`   | `CliController.CliStageListener.onOptimizationPhase`                 | write `<basename>_<func>_<phase>.dot` to `-D` |

## Summary

PA6 had two parts: extending Eta to Rho (records, null, break, module
interfaces), and a bakeoff (register allocation and optimizations).

One of the most annoying parts was the module linker. Making multi-file programs
work required correctly threading record schemas from imported modules into the
IRGenerator, handling self-imports to prevent duplicated methods, and emitting
bridge constructors when a `.ri` interface exposes fewer record fields than the
`.rh` implementation. Several subtle bugs (cross-module field index lookup,
negative global initializers, CLI path resolution) only surfaced during
integration testing.

The most interesting design decision was the TypeChecker's 4-pass structure for
records. Because a record field can reference another record declared later in
the same file, a single-pass approach would fail. We resolved this with a staged
design: register all names first, then resolve schemas, then collect function
signatures, then check bodies. This cleanly handles all forward-reference cases
without backtracking.

For the bakeoff, the register allocator with move coalescing was the dominant
engineering effort. Graph coloring over an interference graph derived from
liveness analysis requires careful handling of spills, coalescing moves without
introducing cycles, and correctly rewriting instructions after allocation. The
optimizations (SSA-based constant folding, dead code elimination, and an IR-level
inliner) layered on top of the SSA nodes provided by the assignment spec.

All tests pass on macOS. No known bugs at submission time.

## Specification

### Changes

The spec left several behaviors unspecified or ambiguous. Below are the choices
we made and the rationale for each.

**Default initialization**: uninitialized `int`/`bool` variables default to
`0`/`false`; uninitialized record and array variables default to `null`. The
spec does not define initial values, but leaving them undefined would make
programs non-deterministic. Zero/null is the natural empty value for each type
and matches what `_eta_alloc` returns (zeroed memory), so no extra work is
needed at allocation time.

**Bridge constructors**: when a `.ri` interface exposes fewer record fields than
the `.rh` implementation, we emit a bridge constructor that takes only the
visible fields and zeros out the hidden ones. The alternative — requiring the
caller to supply all fields — would break the abstraction the interface is meant
to provide. Zeroing hidden fields guarantees the record is always in a valid,
defined state regardless of what the hidden fields contain.

**Record name uniqueness across imports**: re-declaring a record name that was
already introduced by a transitively imported module is a type error. We chose
global uniqueness rather than module-scoped names because the spec does not
define a qualified name syntax for record types at use sites; allowing two `Foo`
types to coexist silently would make type checking ambiguous at every `Foo(...)`
constructor call and field access.

**Negative global initializers**: global variable declarations accept negated
integer literals (e.g., `RE_START: int = -2000`). The spec permits integer
literals as global initializers; negation is the one unary operation that
appears in common constant definitions and cannot be expressed otherwise. We
accept only `UnaryMinus(IntLiteral)` at the top level — not arbitrary
expressions — to keep the rule minimal while covering the necessary case.

### Previous Assignment Bugs

There were no bugs from PA5, and there were no regressions during Rho implementation.

## Design and Implementation

### Architecture

#### Full Compiler Pipeline

The frontend structure is broadly the same as PA5, with PA6's new Rho support
and optimization stages inserted:

```
Source (.rh/.eta)
  → Lexer   (new tokens: record, null, break, '.')
  → Parser  (new AST nodes: RecordDefinition, RecordConstructor, FieldAccess,
              FieldAccessTarget, NullLiteral, BreakStatement, GlobalVariableDeclaration)
  → TypeChecker  (4-pass for records; null inference; break validation)
  → TypedASTRenamer  (alpha-rename then ABI-rename)
  → [optional] TypedASTOptimizer
  → IRGenerator  (record schema map, synthetic constructors, field access IR, null checks)
  → IRLowerer
  → [optional] IRConstFoldVisitor
  → BasicBlockOrderer
  → [IRModuleLinker: recursive compilation of imported modules, bridge constructors]
  → [OptimizationPipeline: module / SSA / memory / loop / machine phases]
  → Tiler  (no new tiles needed — field access lowers to MEM/ADD)
  → RegisterAllocator
  → AssemblyEmitter
```

#### TypeChecker — 4-pass structure for records

Records require forward references (a record can have a field of another record defined later), so
the TypeChecker uses a multi-pass design:

1. **`registerRecordNames`** — scan all definitions, register each record name (with empty schema)
   so forward references are resolved.
2. **`resolveRecordSchemas`** — resolve field types, detect duplicate fields, register the record
   constructor as a function type `(field_types...) → RecordType`.
3. **`collectSignatures`** — bind all top-level function signatures.
4. **`checkBodies`** — typecheck all function bodies.

Null is handled in a checking context: when the expected type is a record or array, `null` is
accepted
and typed as that expected type. Attempting to assign `null` to `int` or `bool` is rejected.
Equality
comparison (`==`, `!=`) between a reference type and `null` is allowed; comparing `null` with a
primitive is rejected.

#### IRGenerator — records and null

Before translating function bodies, IRGenerator builds a `recordSchemas` map from record name to
field list. This map powers `fieldIndex(recordName, fieldName)` lookups during translation.

For each record definition, IRGenerator emits a synthetic **constructor function**:

```
_ImoduleName_RecordName_r<len><name>_<param_abis>(args...):
    copy args to named temps
    base = _eta_alloc(n * 8)     // allocate n fields, 8 bytes each
    MEM[base + 0*8] = field_0
    MEM[base + 1*8] = field_1
    ...
    return base
```

**Field read** (`p.x` where x is at index `idx`):

```
tObj = eval(p)
CJUMP(tObj != 0, ok, null_err)
null_err: _eta_out_of_bounds()
ok:
result = MEM[tObj + idx*8]
```

**Field write** (`p.x = v`): same null check, then `MEM[tObj + idx*8] = v`.

**Null literal**: `CONST 0`.

**Break**: `translateStmt` takes a `breakLabel` parameter threaded through all statement
translations. A `break` statement emits `JUMP breakLabel`. The `while` loop sets `breakLabel`
to its exit label before translating the body.

**Default initialization**: after allocating space for a declared variable, uninitialized
primitives emit `MOVE temp, CONST 0`. Sized arrays are allocated. Unsized arrays and records
emit `MOVE temp, CONST 0` (null).

#### Module Linker — interface prefix and bridge constructors

`IRModuleLinker` recursively compiles `use`-imported `.rh` modules. For each module:

1. Parse and typecheck the `.rh` source.
2. Call `TypeChecker.validateAgainstRhoInterface(moduleName, typed)` — throws
   `InterfaceMismatchException` if the `.ri` declares a function or record that the `.rh`
   doesn't implement with a matching signature/prefix.
3. Call `TypeChecker.getInterfacePrefixRecords(moduleName, typed)` — returns a map from
   record name to the number of interface-visible fields, for records where the `.ri` exposes
   a strict prefix of the `.rh` fields.
4. For each such record, `IRGenerator.generateBridgeConstructor(name, riFieldCount)` emits
   a constructor that takes only the visible fields as arguments and zeros out the hidden fields.
5. ABI-rename, optimize, lower, and merge the IR into the accumulator.

A `visited` set ensures each module is compiled exactly once regardless of how many import paths
lead to it (handles diamond dependency graphs).

**Self-import**: if a `.rh` file contains `use foo` and the file being compiled is itself named
`foo.rh`, the import is silently skipped at two layers: the TypeChecker's `resolveSingleImportR`
returns immediately when `moduleName == selfModuleName`, and the linker pre-seeds the `visited` set
with the self module name before recursion begins. This prevents infinite loops and duplicate
symbol errors when a module is used as both the entry point and a dependency.

**Cross-module record schemas**: the IRGenerator's `recordSchemas` map is seeded with all record
definitions from imported modules (via `TypeChecker.getImportedRecordSchemas()`) before the
current file's IR is emitted. This ensures field index lookups succeed for records defined in
imported modules. The seeding uses `putIfAbsent` so the current module's own definitions take
precedence.

#### CFG and Dot Output

The `CFG` class (`ir/CFG.java`) represents a function's control-flow graph as a
list of `BasicBlock` records. Each block holds a label, a body (non-terminal
statements), and an optional terminal (`IRJump`, `IRCJump`, or `IRReturn`). The
class tracks forward `successors` and backward `predecessors` maps for O(1) edge
queries used by SSA construction, dominator-tree computation, and LICM.

`--optcfg <phase>` writes one Graphviz `.dot` file per function per requested
phase into the `-D` directory, named `<basename>_<funcname>_<phase>.dot`. The
format:

```dot
digraph CFG {
  node [shape=box, fontname="monospace"];
  "entry_label" [shape=box, fontname="monospace",
      label="entry_label:\l(MOVE (TEMP t1) (CONST 0))\l(JUMP (NAME loop))\l"];
  "loop" [shape=box, fontname="monospace",
      label="loop:\l(CJUMP (LT (TEMP t1) (TEMP n)) body exit)\l"];
  "body" [shape=box, fontname="monospace",
      label="body:\l(MOVE (TEMP t1) (BINOP ADD (TEMP t1) (CONST 1)))\l(JUMP (NAME loop))\l"];
  "exit" [shape=box, fontname="monospace",
      label="exit:\l(RETURN (TEMP t1))\l"];
  "entry_label" -> "loop";
  "loop" -> "body";
  "loop" -> "exit";
  "body" -> "loop";
}
```

Each basic block is a left-justified monospace box whose first line is the block
label and remaining lines are its IR statements in S-expression form. Edges are
directed arrows. The `initial` and `final` phases always record the pre- and
post-optimization IR; intermediate phase names (`ssa`, `memory`, `loop`,
`post-loop-cleanup`) are only emitted if the corresponding phase flag is enabled.

### Tiles

No new tile patterns were added. All Rho constructs lower to standard IR nodes that existing
tiles handle:

- **Field read**: `MEM(ADD(base, CONST(8*idx)))` — handled by the existing `MEM`/`ADD` tile.
- **Field write**: same address as an lvalue, wrapped in the existing assignment tiles.
- **Null check**: `CJUMP(NEQ(base, CONST 0), ok, err)` — standard conditional branch.
- **Constructor call**: `CALL(_eta_alloc, ...)` followed by `MOV MEM[...], arg` sequences —
  handled by existing call and store tiles.
- **Null literal**: `CONST 0` — handled by the existing constant tile.

### Patterns

No new instruction patterns. The tiler pattern-matches the IR produced by the constructs above
using the same rules as for array operations (which similarly use `MEM`/`ADD` offsets).

### Tiling Algorithm

Unchanged from PA5. The DP tiler covers all generated IR shapes with existing patterns.

### ABI / Calling Convention

Record types are encoded in ABI-mangled function names as `r<len><name>`, where `<len>` is the
ASCII decimal length of the record name. For example, `Point` → `r5Point`.

Examples:

- `f(p: Point): int` in module `shapes` → `_Ishapes_f_ir5Point`
- `Point(x: int, y: int): Point` constructor → `_Ishapes_Point_r5Pointii`
- Bridge constructor for `Point{x,y}` interface with `Point{x,y,label}` impl →
  `_Ishapes_Point_r5Pointii` (same ABI — takes 2 ints, returns Point)

Records are passed and returned as 8-byte pointers (same as arrays), fitting naturally into the
existing single-register return convention. No stack-based record passing is needed.

### Register Allocation

`GraphColoringRegAlloc` (Briggs-style, Appel *Modern Compiler Implementation* ch.

11) runs an outer iteration loop that repeats until no actual spills remain.

**Liveness** (`AsmLiveness`): backward dataflow over the abstract-assembly
instruction list. Each instruction declares its `def` temps and `use` temps.
Live-in/out sets are iterated to fixed point, producing a per-instruction
live-temp set used to seed interference edges.

**Interference graph** (`InterferenceGraph`): two temps interfere if both are
simultaneously live at any program point and are not connected by a copy move.
Physical registers are pre-colored; temps start uncolored. K = 14 allocatable
x86-64 registers (all caller-saved and callee-saved general-purpose registers,
excluding `rsp` and the frame pointer).

**Move set** (`MoveSet`): every `mov dst, src` instruction is registered as a
coalescing candidate. A node is *move-related* if it appears in any active or
worklist move; move-related nodes are deferred from simplification to preserve
coalescing opportunities.

**Worklist split**: each temp is classified at construction time into one of
three worklists: `simplify` (low degree, not move-related), `freeze` (low
degree, move-related), or `spill` (high degree, regardless of move-relatedness).

**Main loop**: while any worklist is non-empty, exactly one action fires per
iteration:

1. *Simplify*: pop a node from `simplify`, push onto the select stack, decrement
   neighbor degrees (which may reclassify neighbors from `spill` to `simplify` or `freeze`).
2. *Coalesce*: pick a move `(u, v)` from the active-move set. Merge using the
   Briggs criterion: safe if the combined node would have fewer than K
   high-degree (≥ K) neighbors. If merged, the combined node joins the
   appropriate worklist.
3. *Freeze*: give up on coalescing a low-degree move-related node — move it to
   `simplify` and release its pending moves to the frozen set.
4. *Select spill*: push the highest-degree node onto the select stack as a
   potential spill.

**Color assignment**: pop the select stack and assign each node the lowest
color (register) not used by any already-colored neighbor. Nodes that cannot be
colored are marked as *actual spills*.

**Spill rewriting** (`SpillRewriter`): each actually-spilled temp gets a stack
slot (8 bytes, 16-byte frame aligned). For every definition of the temp a store
is inserted after the instruction; for every use a load is inserted before. A
fresh carrier temp is introduced for each load/store pair. The outer loop then
re-runs with the rewritten instruction list; iterated spilling converges because
each rewrite introduces only machine-width fresh temps that can always be colored.

**SSA destruction and parallel-copy lowering**: before register allocation,
`SSADestructor` replaces every phi-node with parallel copies at the end of each
predecessor block. Cycles in the parallel-copy set are broken by a temporary
swap sequence using a fresh `_ssa_tmp` name. The resulting `mov dst, src`
instructions are the primary input to move coalescing — eliminating them is the
coalescer's main function, making a separate copy-propagation pass at the machine
level unnecessary.

### Assembly Emitter

Unchanged from PA5. Field access and null checks lower to the same `mov`/`cmp`/`je` patterns
as array bounds checks.

### Optimizations

#### Optimization Framework

The optimization infrastructure centers on four cooperating types:

- **`OptimizationConfig`**: an immutable record of ten boolean flags covering
  every phase (e.g., `ssaPhaseEnabled`, `loopPhaseEnabled`, `irInlinerEnabled`,
  `regAllocEnabled`). Constructed by `OptimizationConfig.Builder`, which accepts
  `-O<name>` flag names via `withOpt` and delegates flag assignment to
  `OptimizationRegistry`.
- **`OptimizationRegistry`**: the single source of truth mapping each
  user-visible `-O<name>` flag to the phase flags it implies. For example,
  `-Ocse` enables only `ssaPhase`; `-Olicm` enables only `loopPhase`; `-Oinl`
  enables the `irInliner` toggle (a separate flag from the phase flags because
  inlining runs as a module pass, not a function pass). Unimplemented stubs
  (`-Osr`, `-Olu`, `-Opre`, `-Ovn`, `-Osa`) are accepted by the CLI but their
  `apply` is a no-op and they are excluded from `--report-opts` output.
- **`PassResult<T>`**: returned by every pass. Carries the (possibly unchanged)
  IR unit, a `changed` boolean, and a `PreservedAnalyses` descriptor. If
  `changed` is false, `PassResult.unchanged` automatically sets
  `PreservedAnalyses.all()` so downstream passes reuse cached analysis results
  without recomputation.
- **`AnalysisManager<Target>`**: a name-keyed cache of computed analyses for the
  current IR unit. `getOrCompute(key)` returns the cached result if present,
  otherwise calls the analysis function and caches the result. After each pass,
  `afterPass` either clears the entire cache (if `changed = true`) or retains
  only explicitly preserved entries, so a run of no-op passes pays zero
  re-analysis cost.

`OptimizationPipeline` assembles the phase lists at construction time, runs all
module passes first, then drives each IR phase by calling `runIrFunctionPasses`
(which creates a fresh `AnalysisManager` per function and threads it through
every pass). The `PhaseListener` interface lets the CLI receive a per-phase
`IRCompUnit` snapshot and write `--optir` / `--optcfg` artifacts without the
optimizer knowing about file I/O.

`CompilerPipeline` and `IRModuleLinker` call
`TypedASTOptimizer.runAllOptimizationPasses` whenever
`frontendAstPhaseEnabled` is set in `OptimizationConfig`. This phase runs before
IR generation and shrinks obvious high-level constructs while the program still
has structured loops, blocks, and source-level expression trees.

#### Phase Model and Pass Ordering

Eight ordered phases total, including the pre-IR Typed AST phase. The seven
post-IR phases are controlled directly by `OptimizationConfig` and are skipped
entirely when disabled.

| Phase                     | Passes (in order)                                                                                                          |
|---------------------------|----------------------------------------------------------------------------------------------------------------------------|
| **Frontend Typed AST**    | `TypedASTOptimizer.runAllOptimizationPasses`                                                                               |
| **Module**                | `IRInlinerPass` (if `-Oinl`), `FunctionEffectsPass`                                                                        |
| **SSA**                   | `InstCombinePass`, `SimplifyCFGPass`, `DCEPass`, `ReassociatePass`, `SCCPPass`, `SimplifyCFGPass`, `DCEPass`, `GVNCSEPass` |
| **Memory**                | `DSEPass`                                                                                                                  |
| **Loop**                  | `LICMPass`                                                                                                                 |
| **Post-loop cleanup**     | `SelfRecursiveTailCallPass`, `SiblingTailCallPass`, `DCEPass`, `SimplifyCFGPass`                                           |
| **Machine pre-regalloc**  | `PeepholePass`                                                                                                             |
| **Machine post-regalloc** | `DirectTailCallElimPass`, `PeepholePass`                                                                                   |

Ordering rationale:

- **Typed AST phase before IR generation**: while the program is still in
  structured AST form, it is easy to recognize source-level constants, tiny
  helper functions, canonical counted loops, and simple dead branches. Doing
  these rewrites before lowering reduces IR size and exposes simpler CFGs to the
  later SSA passes.
- **Inlining before SSA**: after inlining, the callee body appears in the caller
  with the call arguments as explicit temps. SCCP can then propagate literal
  arguments that were opaque across the call boundary — gains impossible without
  inlining first.
- **`FunctionEffectsPass` after inliner**: once inlining is done, the effect
  summary knows which remaining in-module calls are side-effect-free. This lets
  LICM hoist calls to pure functions and GVN-CSE treat them as CSE-able
  expressions.
- **InstCombine → Reassociate → SCCP cascade**: InstCombine simplifies
  individual expressions; Reassociate restructures trees to surface buried
  constants; SCCP propagates constants globally. Running in this order means SCCP
  sees pre-simplified expressions and folds more branches.
- **SCCP → SimplifyCFG → DCE (repeated)**: SCCP converts constant-conditioned
  `CJUMP`s to unconditional `JUMP`s; SimplifyCFG removes now-unreachable
  successor blocks; DCE removes definitions reachable only through dead blocks.
- **GVN-CSE last in SSA phase**: expressions are maximally simplified and dead
  branches are gone, so the expression-key map sees the smallest possible set,
  maximizing hit rates.
- **LICM after SSA phase**: invariant detection requires knowing which temps are
  defined outside the loop — the SSA phase must have already eliminated spurious
  defs so the hoistability check is accurate.
- **Tail-call passes in post-loop cleanup**: `SelfRecursiveTailCallPass` operates
  on destructed (non-SSA) IR, referring to `_ARGi`/`_RVi` names directly. DCE
  and SimplifyCFG follow to prune any now-dead post-recursion code.
- **Machine passes flanking register allocation**: pre-regalloc peephole cleans
  naive tiler output; post-regalloc peephole handles self-moves from coalescing
  and cleans `DirectTailCallElimPass` output.

#### Why SSA

SSA is the prerequisite for three of our four highest-impact passes. GVN-CSE
relies on the single-def property: since each temp has exactly one definition,
two uses of the same temp are provably the same value, and no kill-on-write
bookkeeping is needed for scalars. SCCP's lattice works directly on SSA defs:
when a def is proved constant all its uses inherit that constant immediately, and
phi-nodes encode the value join across branches. DCE is trivial in SSA: a def is
dead if its use count is zero — no alias analysis required. Copy propagation
falls out for free: a copy `t2 = t1` makes every use of `t2` a direct reference
to `t1`'s defining expression, so DCE eliminates the copy without a dedicated
pass. Constructing SSA once at the start of the SSA phase and destructing it once
at the end avoids the substantial repeated construct/destruct overhead that would
arise from per-pass SSA management.

#### Frontend Typed AST Optimization — `TypedASTOptimizer`

`TypedASTOptimizer` is a high-level simplifier that runs before IR generation.
Its pass bundle is:

1. `inlineFunctions`
2. `simplifyAssumedCollatzLoops`
3. up to three rounds of `inlineFunctions` + `foldConstants` to a fixpoint
4. `foldConstants`
5. `simplifyStaticBoundLoops`
6. `foldConstants`
7. `simplifyControlFlow`
8. `eliminateUnreachableCode`

The goal of this phase is not sophisticated global optimization; it is to
remove source-level redundancy while the program structure is still explicit.
That substantially simplifies the IR emitted by `IRGenerator`.

**Weak function inlining**: small, non-recursive, infrequently called
functions are inlined directly in the Typed AST. The inliner uses conservative
budgets (`MAX_INLINE_NODES = 25`, `MAX_INLINE_NODES_LEAF = 50`,
`MAX_CALL_SITES = 3`) and only rewrites simple call-site shapes (procedure
calls, single-target assignments, single-declarator variable initializers, and
tail-position returns). More complex sites are left to the IR-level inliner.

**Constant folding and local algebraic simplification**: `foldConstants`
evaluates constant arithmetic, boolean, and comparison expressions and also
applies source-level identities such as `x + 0 → x`, `x - 0 → x`, `x * 1 → x`,
`x * 0 → 0` when the other operand is side-effect-free, and `x * 2 → x + x`.
Array and string literal concatenations are flattened while still in AST form.

**Collatz-loop collapse**: `simplifyAssumedCollatzLoops` recognizes the
canonical loop
`while (n > 1) { if ((n / 2) * 2 == n) n = n / 2 else n = 3 * n + 1 }`
and rewrites it to `n = 1` under the team's explicitly documented
"assume Collatz is true on this machine integer domain" optimization axiom.

**Static counted-loop simplification**: `simplifyStaticBoundLoops` threads a
small local constant environment through blocks and rewrites loops whose trip
count is statically known and bounded (`MAX_STATIC_LOOP_TRIPS = 32`). This
effectively performs a source-level unrolling/specialization pass for tiny
counted loops before CFG construction.

**Control-flow cleanup**: `simplifyControlFlow` collapses `if` / `if-else` /
`while` constructs when their conditions fold to constants, and
`eliminateUnreachableCode` truncates blocks after `return` or `break` so dead
statements never reach IR generation.

#### Algebraic Simplification — `InstCombinePass`, `ReassociatePass`

`InstCombinePass` performs local algebraic simplification and constant folding
over individual IR expressions:

- **Constant folding**: `CONST(a) OP CONST(b)` → `CONST(result)` for all binary
  operators.
- **Identity elimination**: `x + 0 → x`, `x * 1 → x`, `x & 0 → 0`, etc.
- **Strength reduction**: `x * 2^k → x << k`; `x / 2^k` (signed) →
  `ARSHIFT(x + bias, k)` using sign-bit bias to round toward zero per Eta
  semantics; `x % 2^k` similarly.
- **Divisibility tests**: `((x / 2^k) * 2^k) == x` → `(x & (2^k - 1)) == 0`
  (handles Collatz-style parity checks).
- **Reflexive comparisons**: `x == x → 1`, `x != x → 0` for obviously-pure
  expressions.

`ReassociatePass` restructures associative expression trees (e.g., `(x + C1) +
C2 → x + (C1 + C2)`) to surface nested constants that `InstCombinePass` can
then fold.

#### Constant Propagation — `SCCPPass`

Sparse conditional constant propagation over SSA IR. Iterates a three-value
lattice (TOP / CONST(v) / BOTTOM) to fixed point over all statements, then
rewrites every constant-valued temp use to `CONST` and folds every
constant-conditioned `CJUMP` to an unconditional `JUMP`. The follow-up
`SimplifyCFGPass` + `DCEPass` pair then prunes the now-unreachable branch and
any definitions only reachable from it.

The implementation omits the full SCCP edge-executability tracking for
simplicity: phi nodes whose inputs come from statically-dead branches still
degrade to BOTTOM. The dead-branch case is still cleaned by the
`SimplifyCFG → DCE` chain following CJUMP-folding.

#### Copy Propagation

There is no dedicated copy propagation pass. SSA form makes it implicit: since
each temp has exactly one definition, a copy `t2 = t1` means every use of `t2`
already refers directly to `t1`'s defining expression. DCE then removes the
now-dead copy. Move coalescing in the register allocator eliminates any
remaining physical copy moves between registers.

#### Common Subexpression Elimination — `GVNCSEPass`

Dominator-tree-scoped global value numbering. DFS over the dominator tree
threads an `ExpressionKey → defining temp` map; at each statement, a pure
scalar expression or immutable load whose value is already in the map is
replaced with a reference to the dominating temp. Entries added at a dom-tree
node are popped on backtrack so siblings don't share. Requires SSA form (the
single-def property means no kill-on-write bookkeeping is needed for temps).

#### Dead Code and Dead Store Elimination — `DCEPass`, `DSEPass`

`DCEPass` iteratively removes temp-defining statements (including phi nodes)
whose defined temp has zero uses and whose RHS is side-effect-free and
non-trapping (no division, no memory loads, no calls). It runs to fixed point
within each invocation since removing one dead def can expose others.

`DSEPass` performs intra-block dead store elimination: within a single basic
block, if two stores target the same memory address with no intervening read,
aliasing write, or call between them, the earlier store is dropped.
Cross-block DSE is not performed.

#### Function Inlining — `IRInlinerPass`

IR-level function inliner (pre-SSA module pass). Replaces direct calls to
small, non-recursive callees with the callee body in-place, renaming all temps
and labels with a per-call-site suffix. Runs up to four fixpoint rounds so
that inlining can expose further opportunities transitively.

Inlining criteria: the callee must not be `main`, must not be directly or
transitively self-recursive, and must have no indirect calls. The size budget
is 60 IR nodes for leaf functions (no outgoing calls), 40 for non-leaf
functions, or 200 if the function has exactly one call site (in which case
inlining eliminates the callee entirely).

#### Loop-Invariant Code Motion — `LICMPass`

Hoists pure, non-trapping, loop-invariant computations out of natural loops
into a unique preheader block. The pass processes innermost loops first
(smaller body sizes), skips loops without a unique preheader (a single
outside predecessor ending in an unconditional jump to the header), and
iterates to fixed point to handle chains of invariant expressions where one
hoistable def unlocks another.

Hoistable shapes: `MOVE(TEMP t, expr)` where `expr` contains no memory reads
of mutable locations, no calls, and no division/mod, and every temp it reads
is either defined outside the loop or by another hoistable statement in the
same loop.

#### Tail Call Elimination — `SelfRecursiveTailCallPass`, `DirectTailCallElimPass`

`SelfRecursiveTailCallPass` rewrites self-recursive tail calls as loops. When
a basic block ends with `CALL(currentFunction, args)` immediately followed by
`RETURN(the call's return values)`, with only pure side-effect-free moves
between the call and return, it rewrites the call to: evaluate all args into
fresh temps, bind them into the function's `_ARGi` parameter temps, then
`JUMP` to the function entry. This eliminates the recursive stack frame
entirely.

`SiblingTailCallPass` identifies cross-function tail calls and annotates them
in `SiblingTailCallFacts`. `DirectTailCallElimPass` (machine phase, post
register allocation) rewrites annotated call sites to pop the current frame
before jumping to the callee, reusing the caller's stack slot.

#### Peephole Optimization — `PeepholePass`

Machine-level forward sweep over the instruction list, run to fixed point.
Patterns:

- `mov R, R` → drop (post-coalescer cleanup of self-moves).
- `imul R, 2^k` → `shl R, k` (strength reduction).
- `cmp R, 0` → `test R, R` (shorter encoding; identical SF/ZF for the
  following `Jcc`).
- Unconditional `jmp L` immediately followed by `L:` → drop the jump
  (fall-through folding).

#### Move Coalescing — register allocator

The graph-coloring register allocator (Briggs-style, following Appel
*Modern Compiler Implementation* ch. 11) performs iterated move coalescing.
The main loop repeatedly does one of: simplify (push a low-degree,
non-move-related node onto the select stack), coalesce (merge two nodes
connected by a copy move using the Briggs criterion — safe if the combined
node has fewer than K high-degree neighbors), freeze (give up on coalescing
a low-degree move-related node), or select-spill (pick a high-degree node
for potential spilling). After the stack is fully built, colors are
assigned by popping nodes and picking a color unused by any neighbor; any
node that cannot be colored triggers a spill round with loads/stores
inserted by `SpillRewriter`, after which the whole pipeline re-runs.

#### Pass Synergies

The compound gain comes from passes enabling each other:

- **Inlining → SCCP**: after `IRInlinerPass` copies a callee body into the call
  site, the callee's parameters become explicit temps. SCCP propagates literal
  call arguments that were opaque across the call boundary, folding branches the
  callee could not have seen.
- **SCCP → SimplifyCFG → DCE cascade**: SCCP folds a constant-conditioned
  `CJUMP` to `JUMP`. SimplifyCFG removes the unreachable successor. DCE removes
  every definition only reachable through that block. The cycle can repeat:
  removing definitions may expose more constant temps for SCCP.
- **InstCombine + Reassociate → SCCP**: Reassociate moves constants to canonical
  positions so SCCP encounters pre-folded sub-expressions and needs fewer
  lattice-descent iterations.
- **LICM → DCE**: hoisting a loop-invariant expression leaves the original
  `MOVE` in the loop body with a now-unused defined temp. DCE removes it on the
  next pass.
- **GVN-CSE → DCE**: replacing a redundant computation with a reference to the
  dominating temp leaves the old definition with zero uses. DCE removes it.
  Together the two passes eliminate redundant work without programmer intervention.
- **Move coalescing → peephole**: coalescing merges copy-connected nodes, often
  assigning the same physical register to both ends of a `mov`. The peephole pass
  then drops the resulting `mov R, R` self-moves. `DirectTailCallElimPass` and
  the second peephole pass clean up the `LEAVE; JMP` sequences that remain after
  cross-function tail-call rewriting.

## Testing

All tests pass on macOS and via Docker (Linux). Tests are in
`src/test/resources/examples/rhotest/` (87 positive end-to-end programs) and
`src/test/resources/examples/` (negative type-checking fixtures).

**Record construction and field access**: single and multi-field records, field
reads, field writes (mutation), nested records, records returned from functions,
and records stored in arrays.

**Null safety**: null literals accepted for record and array types; null
dereference triggers a runtime out-of-bounds error; null equality comparisons
(`p == null`, `null != null`) evaluate correctly. Negative cases confirm null
cannot be assigned to `int` or `bool`.

**Break**: `break` exits only the immediately enclosing loop; nested loops where
an inner `break` must not affect the outer loop.

**Default initialization**: uninitialized `int`/`bool` start as `0`/`false`;
uninitialized records and arrays start as `null`.

**Module interfaces and visibility**: functions and fields not in a `.ri` file
are inaccessible to importers; the interface prefix constraint is enforced at
compile time. Negative cases cover signature mismatches, missing records, and
field type/name discrepancies between `.ri` and `.rh`.

**Module linking**: diamond imports (a shared dependency compiled exactly once),
bridge constructors (constructor taking only interface-visible fields), hidden
implementation functions, and same-named globals across modules that must not
collide after ABI renaming.

**Negative type checking**: 72 fixtures confirm the type checker rejects
ill-typed programs — unknown record types, duplicate record definitions, wrong
constructor argument count, null assigned to primitive types, and others.

**Optimization correctness**: existing PA5 programs (primes, ack, arrays, kmp)
are re-run with all optimization passes enabled to verify no regressions.

**Complex programs**: linked lists, binary trees, graphs, a regex matcher, and a
LISP interpreter are used as integration tests exercising records and modules
together.

## Work plan

All major components were developed through peer programming. The work proceeded
in two parallel tracks: one member drove lexing, parsing, IRGen (records, null,
break, default initialization), and the module linker (bridge constructors,
diamond imports, self-import), while another drove the TypeChecker 4-pass
refactor, the graph-coloring register allocator with move coalescing, and the
SSA-based optimization passes (constant folding, inlining). Both tracks ran
concurrently during the first week (Apr 27 – May 2), with integration and bug
fixes in the second week (May 2 – May 13). The key dependency was TypeChecker
completion before IRGen could be fully tested; this was resolved early via a
shared type schema interface agreed on before either component was finished.

## AI usage

- We used Codex to generate a macOS version of the runtime library, allowing
  us to run the `./linketa.sh` script outside the runtime. This made
  testing much easier, since the docker performance is quite bad.
- We used Codex to generate test programs using Rho. Because Rho has records,
  it can express many non-trivial programs. In particular, we had Codex generate
  a LISP interpreter, a regex matcher, and graph/tree algorithms that served as
  integration tests.
- Claude Code was used to help triage register allocator errors, particularly
  for diagnosing spill-related bugs and interference graph construction issues.
- Claude Code helped us write benchmark test cases and tweak them until we 
  had the desired length and detail. 

## Known problems

No known bugs at submission time.

## Benchmarks

Benchmarks live in `benchmarks/` — 30 programs across ten optimization categories,
three per category. The naming convention is `<category>_<description>.eta` where
`<category>` matches the corresponding `-O<name>` flag.

| Category | Flag     | What the three programs exercise                                                                     |
|----------|----------|------------------------------------------------------------------------------------------------------|
| `alg`    | `-Oalg`  | modular arithmetic chain; pow2 division with sign bias; pow2 multiplication strength reduction       |
| `cf`     | `-Ocf`   | long arithmetic constant chain; branch whose condition is a constant; composite folded constant      |
| `copy`   | `-Ocopy` | simple temp-to-temp copy chain; copies crossing branch points; aliased loop variable                 |
| `cp`     | `-Ocp`   | chained assignments where constants flow through phis; Collatz conditional; phi-node constant inputs |
| `cse`    | `-Ocse`  | repeated array-index expression; polynomial with shared subterms; explicit redundant expression tree |
| `dce`    | `-Odce`  | dead branch body; dead store before overwrite; unused local variables                                |
| `inl`    | `-Oinl`  | tiny callee (under leaf budget); chain of pure calls; mutual-recursion with one hot path             |
| `licm`   | `-Olicm` | loop-invariant arithmetic hoisting; array `.length` hoisting; nested loop with inner-invariant expr  |
| `mc`     | `-Omc`   | long move chain through phi nodes; phi-heavy function; tail-countdown loop with many copies          |
| `reg`    | `-Oreg`  | iterative Fibonacci (many live temps); function with more locals than registers; tight summation     |

`benchmarks/results.csv` has one row per program. Columns:

| Column             | Meaning                                                                |
|--------------------|------------------------------------------------------------------------|
| `benchmark`        | benchmark name                                                         |
| `optimization`     | category                                                               |
| `t_spill_orig_ms`  | runtime ms: spill-all allocator, no target optimization                |
| `t_graph_orig_ms`  | runtime ms: graph-coloring allocator, no target optimization           |
| `t_target_only_ms` | runtime ms: graph-coloring allocator + target category enabled         |
| `t_all_opts_ms`    | runtime ms: all optimizations enabled                                  |
| `speedup_alloc`    | `t_spill / t_graph` — register allocator contribution                  |
| `speedup_target`   | `t_graph / t_target` — contribution of the category's own optimization |
| `speedup_combined` | `t_target / t_all` — remaining gain from other optimizations           |
| `speedup_total`    | `t_spill / t_all` — end-to-end speedup over the naive baseline         |

## Comments

Making a proper register allocator is very difficult. It was hard to
appreciate the difficulty in constructing a good register allocation
algorithm until we had to implement one ourselves. 
