package ag2583.sz684.clm357.amh445.bonix.ir.interpret;

import ag2583.sz684.clm357.amh445.bonix.ir.IRNode;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.*;
import ag2583.sz684.clm357.amh445.bonix.ir.visit.InsnMapsBuilder;
import ag2583.sz684.clm357.amh445.util.polyglot.util.InternalCompilerError;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.math.BigInteger;
import java.util.*;

/** A simple IR interpreter */
public class IRSimulator {
    /** compilation unit to be interpreted */
    private IRCompUnit compUnit;

    /** map from address to instruction */
    protected Map<Long, IRNode> indexToInsn;

    /** map from labeled name to address */
    private Map<String, Long> nameToIndex;

    /** map from labeled name to global variable address */
    private final Map<String, Long> nameToGlobalVariableAddress;

    /** a random number generator for initializing garbage */
    protected Random r;

    /** heap */
    private ArrayList<Long> mem;

    /** heap size maximum */
    private long heapSizeMax;

    private ExprStack exprStack;
    private BufferedReader inReader;

    private Set<String> libraryFunctions;

    protected static int debugLevel = 0;

    public static final int DEFAULT_HEAP_SIZE = 10240;

    public IRSimulator(IRCompUnit compUnit) {
        this(compUnit, DEFAULT_HEAP_SIZE);
    }

    public IRSimulator(IRCompUnit compUnit, int heapSize) {
        this.compUnit = compUnit;
        this.heapSizeMax = heapSize;

        r = new Random();
        mem = new ArrayList<>();
        exprStack = new ExprStack();
        inReader = new BufferedReader(new InputStreamReader(System.in));

        libraryFunctions = new LinkedHashSet<>();
        libraryFunctions.add("_Iprint_pai");
        libraryFunctions.add("_Iprinti_pi");
        libraryFunctions.add("_Iprintln_pai");
        libraryFunctions.add("_Ireadln_ai");
        libraryFunctions.add("_Igetchar_i");
        libraryFunctions.add("_Ieof_b");
        libraryFunctions.add("_IparseInt_t2ibai");
        libraryFunctions.add("_IunparseInt_aii");
        libraryFunctions.add("_eta_alloc");
        libraryFunctions.add("_eta_out_of_bounds");
        libraryFunctions.add("_Iassert_pb");

        InsnMapsBuilder imb = new InsnMapsBuilder();
        compUnit = (IRCompUnit) imb.visit(compUnit);
        indexToInsn = imb.indexToInsn();
        nameToIndex = imb.nameToIndex();
        nameToGlobalVariableAddress = new HashMap<>();
        initialize();
    }

    private void initialize() {
        malloc(8);
        for (IRData dataWrapper : compUnit.dataMap().values()) {
            String name = dataWrapper.name();
            long[] data = dataWrapper.data();
            int size = data.length;
            long globalVariableStart = calloc(size * 8);
            nameToGlobalVariableAddress.put(name, globalVariableStart);
            for (int i = 0; i < size; i++) {
                store(globalVariableStart + 8L * i, data[i]);
            }
        }
        for (String ctorFunction : compUnit.ctors()) {
            call(ctorFunction, 0);
        }
    }

    public long malloc(long size) {
        if (size < 0) throw new Trap("Invalid size");
        if (size % Configuration.WORD_SIZE != 0)
            throw new Trap("Can only allocate in chunks of " + Configuration.WORD_SIZE + " bytes!");

        long retval = mem.size();
        if (retval + size > heapSizeMax) throw new Trap("Out of heap!");
        for (int i = 0; i < size; i++) {
            mem.add(r.nextLong());
        }
        return retval;
    }

    public long calloc(long size) {
        long retval = malloc(size);
        for (int i = (int) retval; i < retval + size; i++) {
            mem.set(i, 0L);
        }
        return retval;
    }

    public long read(long addr) {
        int i = (int) getMemoryIndex(addr);
        if (i >= mem.size()) throw new Trap("Attempting to read past end of heap");
        return mem.get(i);
    }

    public void store(long addr, long value) {
        int i = (int) getMemoryIndex(addr);
        if (i >= mem.size()) throw new Trap("Attempting to store past end of heap");
        mem.set(i, value);
    }

    protected long getMemoryIndex(long addr) {
        if (addr % Configuration.WORD_SIZE != 0)
            throw new Trap(
                    "Unaligned memory access: " + addr
                            + " (word size=" + Configuration.WORD_SIZE + ")");
        return addr / Configuration.WORD_SIZE;
    }

    public long call(String name, long... args) {
        return call(new ExecutionFrame(-1), name, args);
    }

    public long call(ExecutionFrame parent, String name, long... args) {
        if (libraryFunctions.contains(name)) {
            final List<Long> ret = libraryCall(name, args);
            for (int i = 0; i < ret.size(); i++) {
                parent.put(Configuration.ABSTRACT_RET_PREFIX + (i + 1), ret.get(i));
            }
            if (!ret.isEmpty()) {
                return ret.getFirst();
            }
        } else {
            IRFuncDecl fDecl = compUnit.getFunction(name);
            if (fDecl == null)
                throw new InternalCompilerError(
                        "Tried to call an unknown function: '" + name + "'");

            long ip = findLabel(name);
            ExecutionFrame frame = new ExecutionFrame(ip);

            for (int i = 0; i < args.length; ++i)
                frame.put(Configuration.ABSTRACT_ARG_PREFIX + (i + 1), args[i]);

            while (frame.advance()) ;

            String typeInName = name.substring(name.lastIndexOf("_") + 1);
            int numReturnVals = 1;
            if (typeInName.charAt(0) == 'p') {
                numReturnVals = 0;
            } else if (typeInName.charAt(0) == 't') {
                StringBuilder number = new StringBuilder();
                for (int i = 1;
                     i < typeInName.length() && Character.isDigit(typeInName.charAt(i));
                     i++) {
                    number.append(typeInName.charAt(i));
                }
                numReturnVals = Integer.parseInt(number.toString());
            }

            if (frame.rets.isEmpty()) {
                for (int i = 0; i < numReturnVals; i++) {
                    String currRetTmp = Configuration.ABSTRACT_RET_PREFIX + (i + 1);
                    parent.put(currRetTmp, frame.get(currRetTmp));
                }
            } else {
                if (frame.rets.size() != numReturnVals) {
                    throw new InternalCompilerError(
                            "Function '" + name + "' declared to return "
                                    + numReturnVals + " values, but it returned "
                                    + frame.rets.size());
                }
                for (int i = 0; i < numReturnVals; i++) {
                    parent.put(Configuration.ABSTRACT_RET_PREFIX + (i + 1), frame.rets.get(i));
                }
            }

            if (numReturnVals > 0) {
                return parent.get(Configuration.ABSTRACT_RET_PREFIX + 1);
            }
        }
        return 0;
    }

    protected List<Long> libraryCall(String name, long[] args) {
        final int ws = Configuration.WORD_SIZE;
        final List<Long> ret = new ArrayList<>();
        try {
            switch (name) {
                case "_Iprint_pai" -> {
                    long ptr = args[0], size = read(ptr - ws);
                    for (long i = 0; i < size; ++i) System.out.print((char) read(ptr + i * ws));
                }
                case "_Iprinti_pi" -> System.out.print(args[0]);
                case "_Iprintln_pai" -> {
                    long ptr = args[0], size = read(ptr - ws);
                    for (long i = 0; i < size; ++i) System.out.print((char) read(ptr + i * ws));
                    System.out.println();
                }
                case "_Ireadln_ai" -> {
                    String line = inReader.readLine();
                    int len = line.length();
                    long ptr = malloc((len + 1) * ws);
                    store(ptr, len);
                    for (int i = 0; i < len; ++i) store(ptr + (i + 1) * ws, line.charAt(i));
                    ret.add(ptr + ws);
                }
                case "_Igetchar_i" -> ret.add((long) inReader.read());
                case "_Ieof_b" -> ret.add((long) (inReader.ready() ? 0 : 1));
                case "_IunparseInt_aii" -> {
                    String line = String.valueOf(args[0]);
                    int len = line.length();
                    long ptr = malloc((len + 1) * ws);
                    store(ptr, len);
                    for (int i = 0; i < len; ++i) store(ptr + (i + 1) * ws, line.charAt(i));
                    ret.add(ptr + ws);
                }
                case "_IparseInt_t2ibai" -> {
                    StringBuilder buf = new StringBuilder();
                    long ptr = args[0], size = read(ptr - ws);
                    for (int i = 0; i < size; ++i) buf.append((char) read(ptr + i * ws));
                    long result = 0, success = 1;
                    try {
                        result = Integer.parseInt(buf.toString());
                    } catch (NumberFormatException e) {
                        success = 0;
                    }
                    ret.add(result);
                    ret.add(success);
                }
                case "_eta_alloc" -> ret.add(calloc(args[0]));
                case "_eta_out_of_bounds" -> throw new OutOfBoundTrap("Out of bounds!");
                case "_Iassert_pb" -> {
                    if (args[0] != 1) throw new Trap("Assertion error!");
                }
                default -> throw new InternalCompilerError("Unsupported library function: " + name);
            }
            return ret;
        } catch (IOException e) {
            throw new InternalCompilerError("I/O Exception in simulator");
        }
    }

    protected void leave(ExecutionFrame frame) {
        interpret(frame, frame.getCurrentInsn());
    }

    private void interpret(ExecutionFrame frame, IRNode insn) {
        if (insn instanceof IRConst c) {
            exprStack.pushValue(c.value());
        } else if (insn instanceof IRTemp t) {
            String tempName = t.name();
            exprStack.pushTemp(frame.get(tempName), tempName);
        } else if (insn instanceof IRBinOp binOp) {
            long rv = exprStack.popValue();
            long lv = exprStack.popValue();
            long result = switch (binOp.opType()) {
                case ADD -> lv + rv;
                case SUB -> lv - rv;
                case MUL -> lv * rv;
                case HMUL -> BigInteger.valueOf(lv)
                        .multiply(BigInteger.valueOf(rv))
                        .shiftRight(64)
                        .longValue();
                case DIV -> {
                    if (rv == 0) throw new Trap("Division by zero!");
                    yield lv / rv;
                }
                case MOD -> {
                    if (rv == 0) throw new Trap("Division by zero!");
                    yield lv % rv;
                }
                case AND -> lv & rv;
                case OR -> lv | rv;
                case XOR -> lv ^ rv;
                case LSHIFT -> lv << rv;
                case RSHIFT -> lv >>> rv;
                case ARSHIFT -> lv >> rv;
                case EQ -> lv == rv ? 1 : 0;
                case NEQ -> lv != rv ? 1 : 0;
                case LT -> lv < rv ? 1 : 0;
                case ULT -> Long.compareUnsigned(lv, rv) < 0 ? 1 : 0;
                case GT -> lv > rv ? 1 : 0;
                case LEQ -> lv <= rv ? 1 : 0;
                case GEQ -> lv >= rv ? 1 : 0;
            };
            exprStack.pushValue(result);
        } else if (insn instanceof IRMem) {
            long addr = exprStack.popValue();
            exprStack.pushAddr(read(addr), addr);
        } else if (insn instanceof IRCall call) {
            int argsCount = call.args().size();
            long[] callArgs = new long[argsCount];
            for (int i = argsCount - 1; i >= 0; --i) callArgs[i] = exprStack.popValue();
            StackItem target = exprStack.pop();
            String targetName;
            if (target.type == StackItem.Kind.NAME) {
                targetName = target.name;
            } else if (indexToInsn.containsKey(target.value)) {
                IRNode node = indexToInsn.get(target.value);
                if (node instanceof IRFuncDecl fd) targetName = fd.name();
                else throw new InternalCompilerError("Call to a non-function instruction!");
            } else {
                throw new InternalCompilerError(
                        "Invalid function call '" + insn
                                + "' (target '" + target.value + "' is unknown)!");
            }
            long retVal = call(frame, targetName, callArgs);
            exprStack.pushValue(retVal);
        } else if (insn instanceof IRName n) {
            String nm = n.name();
            if (nameToGlobalVariableAddress.containsKey(nm)) {
                exprStack.pushValue(nameToGlobalVariableAddress.get(nm));
            } else {
                exprStack.pushName(libraryFunctions.contains(nm) ? -1 : findLabel(nm), nm);
            }
        } else if (insn instanceof IRGet get) {
            String var = get.var();
            if (!frame.shadowVars.containsKey(var)) {
                throw new InternalCompilerError("GET of unset shadow variable '" + var + "'");
            }
            exprStack.pushValue(frame.shadowVars.get(var));
        } else if (insn instanceof IRUndef) {
            exprStack.pushValue(r.nextLong());
        } else if (insn instanceof IRMove) {
            long rv = exprStack.popValue();
            StackItem stackItem = exprStack.pop();
            switch (stackItem.type) {
                case MEM -> {
                    if (debugLevel > 0) System.out.println("mem[" + stackItem.addr + "]=" + rv);
                    store(stackItem.addr, rv);
                }
                case TEMP -> {
                    if (debugLevel > 0) System.out.println("temp[" + stackItem.temp + "]=" + rv);
                    frame.put(stackItem.temp, rv);
                }
                default -> throw new InternalCompilerError("Invalid MOVE!");
            }
        } else if (insn instanceof IRCallStmt callStmt) {
            IRCall syntheticCall = new IRCall(callStmt.target(), callStmt.args());
            interpret(frame, syntheticCall);
            exprStack.popValue();
        } else if (insn instanceof IRExp) {
            exprStack.pop();
        } else if (insn instanceof IRSet set) {
            long value = exprStack.popValue();
            frame.shadowVars.put(set.var(), value);
        } else if (insn instanceof IRJump) {
            frame.setIP(exprStack.popValue());
        } else if (insn instanceof IRCJump cjump) {
            long top = exprStack.popValue();
            String lbl;
            if (top == 0) lbl = cjump.falseLabel();
            else if (top == 1) lbl = cjump.trueLabel();
            else throw new InternalCompilerError(
                        "Invalid value in CJUMP - expected 0/1, got " + top);
            if (lbl != null) frame.setIP(findLabel(lbl));
        } else if (insn instanceof IRReturn ret) {
            int argsCount = ret.rets().size();
            long[] rets = new long[argsCount];
            for (int i = argsCount - 1; i >= 0; --i) {
                rets[i] = exprStack.popValue();
            }
            for (int i = 0; i < argsCount; i++) {
                frame.rets.add(rets[i]);
            }
            frame.setIP(-1);
        }
    }

    private long findLabel(String name) {
        if (!nameToIndex.containsKey(name)) throw new Trap("Could not find label '" + name + "'!");
        return nameToIndex.get(name);
    }

    /** Holds the instruction pointer and temporary registers within an execution frame. */
    public class ExecutionFrame {
        protected long ip;
        protected List<Long> rets;
        private Map<String, Long> regs;
        private Map<String, Long> shadowVars;

        public ExecutionFrame(long ip) {
            this.ip = ip;
            regs = new HashMap<>();
            shadowVars = new HashMap<>();
            rets = new ArrayList<>();
        }

        public long get(String tempName) {
            if (!regs.containsKey(tempName)) {
                put(tempName, r.nextLong());
            }
            return regs.get(tempName);
        }

        public void put(String tempName, long value) {
            regs.put(tempName, value);
        }

        public boolean advance() {
            if (Thread.currentThread().isInterrupted()) return false;

            if (debugLevel > 1) System.out.println("Evaluating " + getCurrentInsn().label());
            long backupIP = ip;
            leave(this);

            if (ip == -1) return false;
            if (ip != backupIP) return true;

            ip++;
            return true;
        }

        public void setIP(long ip) {
            this.ip = ip;
            if (debugLevel > 1) {
                if (ip == -1) System.out.println("Returning");
                else System.out.println("Jumping to " + getCurrentInsn().label());
            }
        }

        public IRNode getCurrentInsn() {
            IRNode insn = indexToInsn.get(ip);
            if (insn == null) throw new Trap("No next instruction.  Forgot RETURN?");
            return insn;
        }
    }

    private static class ExprStack {
        private Stack<StackItem> stack;

        public ExprStack() {
            stack = new Stack<>();
        }

        public long popValue() {
            long value = stack.pop().value;
            if (debugLevel > 1) System.out.println("Popping value " + value);
            return value;
        }

        public StackItem pop() {
            return stack.pop();
        }

        public void pushAddr(long value, long addr) {
            if (debugLevel > 1) System.out.println("Pushing MEM " + value + " (" + addr + ")");
            stack.push(new StackItem(value, addr));
        }

        public void pushTemp(long value, String temp) {
            if (debugLevel > 1) System.out.println("Pushing TEMP " + value + " (" + temp + ")");
            stack.push(new StackItem(StackItem.Kind.TEMP, value, temp));
        }

        public void pushName(long value, String name) {
            if (debugLevel > 1) System.out.println("Pushing NAME " + value + " (" + name + ")");
            stack.push(new StackItem(StackItem.Kind.NAME, value, name));
        }

        public void pushValue(long value) {
            if (debugLevel > 1) System.out.println("Pushing value " + value);
            stack.push(new StackItem(value));
        }
    }

    public static class StackItem {
        public enum Kind {
            COMPUTED, MEM, TEMP, NAME
        }

        public Kind type;
        public long value;
        public long addr;
        public String temp;
        public String name;

        public StackItem(long value) {
            type = Kind.COMPUTED;
            this.value = value;
        }

        public StackItem(long value, long addr) {
            type = Kind.MEM;
            this.value = value;
            this.addr = addr;
        }

        public StackItem(Kind type, long value, String string) {
            this.type = type;
            this.value = value;
            if (type == Kind.TEMP) temp = string;
            else name = string;
        }
    }

    public static class Trap extends RuntimeException {
        public Trap(String message) {
            super(message);
        }
    }

    public static class OutOfBoundTrap extends Trap {
        public OutOfBoundTrap(String message) {
            super(message);
        }
    }
}
