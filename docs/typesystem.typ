#import "@preview/curryst:0.6.0": rule, prooftree

#set page(margin: (x: 1.1in, y: 0.9in))
#set par(justify: true, leading: 0.6em)
#set text(size: 10pt)
#set heading(numbering: "1.")

#let G = $Gamma$
#let Gp = $Gamma'$
#let Gpp = $Gamma''$
#let dashv = $tack.l$
#let lub = math.op("lub")
#let dom = math.op("dom")
#let lvalue = $"lvalue"$
#let nul = math.upright[`null`]

#let irule(name, conclusion, ..premises) = align(center, prooftree(
  rule(name: smallcaps(name), conclusion, ..premises.pos())
))

#align(center)[
  #text(size: 15pt, weight: "bold")[Bonix Typing Rules: Eta + Rho]
  #v(0.2em)
  #text(size: 9pt)[Compiled from `eta_type.pdf`, `rlang.pdf`, and `TypeChecker.java`.]
]

#v(0.6em)

= Syntax of Types

#align(center)[
  #table(columns: 2, stroke: none, align: left, column-gutter: 3em, row-gutter: 0.4em,
    [_Ordinary types_],     $tau ::= "int" | "bool" | tau[] | C$,
    [_Sequences_],          $T ::= (tau_1, ..., tau_n)$,
    [_Statement results_],  $R ::= "unit" | "void"$,
    [_Context entries_],    $sigma ::= "var" tau | "ret" T | "fn" T -> T'$,
    [_Record schemas_],     $kappa ::= "record" C { (f_1, tau_1), ..., (f_n, tau_n) }$,
  )
]

Record types $C$ are nominal; a record schema $kappa$ records its fields as
an ordered list of $("name", "type")$ pairs. The literal $#nul$ inhabits
every record and array type. Inside a `while` body we bind $beta : "unit"$
to track lexical loop enclosure. The function $lub$ is defined by
$lub(R, R) = R$ and $lub("unit", R) = lub(R, "unit") = "unit"$.

= Judgments

#table(columns: 2, stroke: none, align: left, column-gutter: 2em, row-gutter: 0.3em,
  $G tack.r e : tau$,                       [Expression $e$ has type $tau$.],
  $G tack.r e : tau lvalue$,                [$e$ is assignable at type $tau$.],
  $G tack.r s : R dashv Gp$,                [Statement $s$ has result $R$ and produces $Gp$.],
  $G, Gp tack.r d :: tau dashv Gpp$,        [Destination helper for multi-assign.],
  $G tack.r "gd" dashv Gp$,                 [Top-level signature collection.],
  $G tack.r "gd" thick "def"$,              [Top-level body well-formedness.],
  $tack.r "gd"_1 ... "gd"_n thick "prog"$,  [The program is well-typed.],
)

= Expressions

== Literals

#irule("Lit-Int",   $G tack.r n : "int"$)
#irule("Lit-Char",  $G tack.r "char" : "int"$)
#irule("Lit-True",  $G tack.r "true" : "bool"$)
#irule("Lit-False", $G tack.r "false" : "bool"$)
#irule("Lit-Str",   $G tack.r "string" : "int"[]$)
#irule("Lit-Null",  $G tack.r #nul : tau$,  $tau "is a record or array type"$)

== Variables

#irule("Var",
  $G tack.r x : tau$,
  $G(x) = "var" tau$)

== Arithmetic

#irule("Arith-Bin",
  $G tack.r e_1 plus.o e_2 : "int"$,
  $G tack.r e_1 : "int" quad G tack.r e_2 : "int" quad plus.o in {+, -, *, *>>, slash, %}$)

#irule("Arith-Neg",
  $G tack.r -e : "int"$,
  $G tack.r e : "int"$)

== Booleans

#irule("Bool-Bin",
  $G tack.r e_1 minus.o e_2 : "bool"$,
  $G tack.r e_1 : "bool" quad G tack.r e_2 : "bool" quad minus.o in {==, !=, &, |}$)

#irule("Bool-Not",
  $G tack.r !e : "bool"$,
  $G tack.r e : "bool"$)

== Comparisons

#irule("Cmp-Int",
  $G tack.r e_1 minus.o e_2 : "bool"$,
  $G tack.r e_1 : "int" quad G tack.r e_2 : "int" quad minus.o in {==, !=, <, <=, >, >=}$)

#irule("Cmp-Ref",
  $G tack.r e_1 minus.o e_2 : "bool"$,
  $G tack.r e_1 : tau quad G tack.r e_2 : tau quad tau "is array or record" quad minus.o in {==, !=}$)

== Arrays

#irule("Length",
  $G tack.r "length"(e) : "int"$,
  $G tack.r e : tau[]$)

#irule("Arr-Lit",
  $G tack.r {e_1, ..., e_n} : tau[]$,
  $G tack.r e_i : tau thick (forall i in 1..n) quad n >= 0$)

#irule("Arr-Index",
  $G tack.r e_1[e_2] : tau$,
  $G tack.r e_1 : tau[] quad G tack.r e_2 : "int"$)

#irule("Arr-Concat",
  $G tack.r e_1 + e_2 : tau[]$,
  $G tack.r e_1 : tau[] quad G tack.r e_2 : tau[]$)

== Calls

#irule("Fn-Call",
  $G tack.r f(e_1, ..., e_n) : tau'$,
  $G(f) = "fn" (tau_1, ..., tau_n) -> (tau') quad G tack.r e_i : tau_i thick (forall i)$)

== Records

#irule("Rec-Create",
  $G tack.r C(e_1, ..., e_n) : C$,
  $"record" C { (f_1, tau_1), ..., (f_n, tau_n) } in G quad G tack.r e_i : tau_i thick (forall i)$)

#irule("Rec-Field",
  $G tack.r e.f : tau$,
  $G tack.r e : C quad (f, tau) in C$)

The premise $(f, tau) in C$ means: the schema $kappa$ bound to $C$ in $G$
contains the pair $(f, tau)$ in its field list.

= L-values

#irule("LV-Var",
  $G tack.r x : tau lvalue$,
  $G(x) = "var" tau$)

#irule("LV-Index",
  $G tack.r e_1[e_2] : tau lvalue$,
  $G tack.r e_1 : tau[] quad G tack.r e_2 : "int"$)

#irule("LV-Field",
  $G tack.r e.f : tau lvalue$,
  $G tack.r e : C quad (f, tau) in C$)

= Statements

== Sequencing

#irule("Seq",
  $G tack.r {s_1 ... s_n} : R dashv G$,
  $G tack.r s_1 : "unit" dashv Gamma_1 quad ... quad Gamma_(n-1) tack.r s_n : R dashv Gamma_n$)

#irule("Empty", $G tack.r {} : "unit" dashv G$)

== Control flow

#irule("If",
  $G tack.r "if" (e) thick s : "unit" dashv G$,
  $G tack.r e : "bool" quad G tack.r s : R dashv Gp$)

#irule("If-Else",
  $G tack.r "if" (e) thick s_1 thick "else" thick s_2 : lub(R_1, R_2) dashv G$,
  $G tack.r e : "bool" quad G tack.r s_1 : R_1 dashv Gp quad G tack.r s_2 : R_2 dashv Gpp$)

#irule("While",
  $G tack.r "while" (e) thick s : "unit" dashv G$,
  $G tack.r e : "bool" quad G[beta |-> "unit"] tack.r s : R dashv Gp$)

== Procedure calls and returns

#irule("Pr-Call",
  $G tack.r f(e_1, ..., e_n) : "unit" dashv G$,
  $G(f) = "fn" (tau_1, ..., tau_n) -> () quad G tack.r e_i : tau_i thick (forall i)$)

#irule("Return",
  $G tack.r "return" e_1, ..., e_n : "void" dashv G$,
  $G(rho) = "ret" (tau_1, ..., tau_n) quad G tack.r e_i : tau_i thick (forall i)$)

#irule("Break",
  $G tack.r "break" : "void" dashv G$,
  $G(beta) = "unit"$)

== Assignment

#irule("Assign",
  $G tack.r e_1 = e_2 : "unit" dashv G$,
  $G tack.r e_1 : tau lvalue quad G tack.r e_2 : tau$)

== Declarations

#irule("Var-Decl",
  $G tack.r x:tau : "unit" dashv G[x |-> "var" tau]$,
  $x in.not dom(G)$)

#irule("Var-Init",
  $G tack.r x:tau = e : "unit" dashv G[x |-> "var" tau]$,
  $x in.not dom(G) quad G tack.r e : tau$)

#irule("Arr-Decl",
  $G tack.r x : tau[e_1]...[e_n] underbrace([]...[], m) : "unit" dashv G[x |-> "var" tau underbrace([]...[], n+m)]$,
  $x in.not dom(G) quad G tack.r e_i : "int" thick (forall i) quad n >= 1 quad m >= 0$)

== Multi-assignment

A destination $d$ is one of: $x:tau$, $x$, $e_1[e_2]$, $e.f$, or $\_$.

#irule("Dest-Decl",
  $G, Gp tack.r x:tau :: tau dashv Gp[x |-> "var" tau]$,
  $x in.not dom(Gp)$)

#irule("Dest-Var",
  $G, Gp tack.r x :: tau dashv Gp$,
  $G(x) = "var" tau$)

#irule("Dest-Drop", $G, Gp tack.r \_ :: tau dashv Gp$)

#irule("Dest-Index",
  $G, Gp tack.r e_1[e_2] :: tau dashv Gp$,
  $G tack.r e_1 : tau[] quad G tack.r e_2 : "int"$)

#irule("Dest-Field",
  $G, Gp tack.r e.f :: tau dashv Gp$,
  $G tack.r e : C quad (f, tau) in C$)

#irule("Multi-Assign",
  $G tack.r d_1, ..., d_n = e_1, ..., e_n : "unit" dashv Gamma_(n+1)$,
  $G tack.r e_i : tau_i thick (forall i) quad Gamma_1 = G quad G, Gamma_i tack.r d_i :: tau_i dashv Gamma_(i+1)$)

#irule("Multi-Assign-Call",
  $G tack.r d_1, ..., d_n = f(e_1, ..., e_m) : "unit" dashv Gamma_(n+1)$,
  $G(f) = "fn" (tau_1, ..., tau_m) -> (tau'_1, ..., tau'_n) quad G tack.r e_i : tau_i quad G, Gamma_i tack.r d_i :: tau'_i dashv Gamma_(i+1)$)

= Top-level

#irule("Top-Var",
  $G tack.r x:tau dashv G[x |-> "var" tau]$,
  $x in.not G$)

#irule("Top-Var-Init",
  $G tack.r x:tau = e dashv G[x |-> "var" tau]$,
  $x in.not G$)

#irule("Top-Proc",
  $G tack.r f(x_1:tau_1, ..., x_n:tau_n) thick s dashv G[f |-> "fn" (tau_1, ..., tau_n) -> ()]$,
  $f in.not dom(G)$)

#irule("Top-Fn",
  $G tack.r f(x_1:tau_1, ..., x_n:tau_n):tau'_1, ..., tau'_m thick s dashv G[f |-> "fn" (tau_1, ..., tau_n) -> (tau'_1, ..., tau'_m)]$,
  $f in.not dom(G)$)

#irule("Top-Record",
  $G tack.r "record" C { (f_1, tau_1), ..., (f_n, tau_n) } dashv G[C |-> kappa]$,
  $C in.not dom(G) quad kappa = "record" C { (f_1, tau_1), ..., (f_n, tau_n) }$)

#irule("Def-Fn",
  $G tack.r f(x_1:tau_1, ..., x_n:tau_n):tau'_1, ..., tau'_m thick s thick "def"$,
  $G[overline(x_i |-> "var" tau_i), rho |-> "ret" (tau'_1, ..., tau'_m)] tack.r s : "void" dashv Gp$)

#irule("Def-Proc",
  $G tack.r f(x_1:tau_1, ..., x_n:tau_n) thick s thick "def"$,
  $G[overline(x_i |-> "var" tau_i), rho |-> "ret" ()] tack.r s : R dashv Gp$)

#irule("Def-Var", $G tack.r x : tau thick "def"$)

#irule("Def-Var-Init",
  $G tack.r x : tau = e thick "def"$,
  $G tack.r e : tau quad e "is a numeric, boolean, or character literal"$)

#irule("Prog",
  $tack.r "gd"_1 ... "gd"_n thick "prog"$,
  $emptyset tack.r "gd"_1 dashv Gamma_1 quad ... quad Gamma_(n-1) tack.r "gd"_n dashv G quad G tack.r "gd"_i thick "def" thick (forall i)$)

= Implicit Rules from `TypeChecker.java`

The following are not in the PDFs but are enforced today.

- *Type equality.* `ArrayType` ignores the optional size hint (`int[20] = int[]`). Records are nominal: $C_1 = C_2$ iff their names match. Primitives are singletons keyed by spelling.
- *Polymorphic literals.* $\{\}$ synthesizes `int[]` by default but is re-elaborated against any expected `τ[]` from context. $#nul$ is similarly elaborated against the expected record/array type.
- *Reachability.* In a block, no statement may follow one of result type `void`. Function bodies must have result type `void`; procedure bodies may have any.
- *Initializers.* Global variable initializers must be a numeric, boolean, or character literal. Array and record globals have no initializer (default to `null` or zero). A declaration combining explicit array dimensions with an initializer is rejected. A multi-declarator declaration with an initializer requires the initializer to be a function call of matching arity.
- *Underscore destinations.* `_` accepts any type; the inferred RHS type is recorded on the typed AST node.

= Bidirectional Checking

#irule("Chk-Sub",
  $G tack.r e arrow.l tau$,
  $G tack.r e : tau$)

#irule("Chk-EmptyArr",
  $G tack.r {} arrow.l tau[]$)

#irule("Chk-Null",
  $G tack.r #nul arrow.l tau$,
  $tau "is a record or array type"$)

#irule("Chk-Arr-Lit",
  $G tack.r {e_1, ..., e_n} arrow.l tau[]$,
  $G tack.r e_i arrow.l tau thick (forall i)$)

#irule("Chk-Index",
  $G tack.r e_1[e_2] arrow.l tau$,
  $G tack.r e_1 arrow.l tau[] quad G tack.r e_2 : "int"$)

#irule("Chk-Concat",
  $G tack.r e_1 + e_2 arrow.l tau[]$,
  $G tack.r e_1 arrow.l tau[] quad G tack.r e_2 arrow.l tau[]$)

Other rules lift trivially via `Chk-Sub`. With these rules in the spec the
implementation matches what's written down: every place a check-mode entry
point exists in `TypeChecker.java` corresponds to one of the rules above.
