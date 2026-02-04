# Programming Assignment 1 - Implementing Lexical Analysis

## Metadata

Authors: Arnab Ghosh (ag2583), Adam Hoskin (amh445), Cam Mazzacane (clm357),
Shawn Zou (sz684)

### Running the Program:

#### Using Gradle (preferred)

On your local machine, ensure you have installed the **Java 25** runtime. Then,
in our directory,
run the
`./etac-build` script (which just runs the `./gradlew installDist` command).
Then, you can run the
compiler using
`./etac`, which is a script that just redirects output to the compiled
executable. That actual
generated executable lives in `/build/install/etac/bin/etac`.

#### Using Docker / the Test Harness

Complete the following instructions from the project root directory (
`campiler`).
Ensure that you have Docker installed with the Docker Daemon running.

1. Build our Docker image using our custom `Dockerfile` built on top of
   charlessherk/cs4120-vm:
   `docker build -t campiler-4120 .`
2. Run the image:
   `docker run -it -v <absolute path to shared folder>:/home/student/shared campiler-4120`
    1. Ensure that the shared folder contains the compiler (this directory).
3. Enjoy your virtual experience (using the test harness)

To run the test harness from inside the Docker image, run:

`eth -compilerpath shared/<project root> eth/tests/pa1/ethScript`

## Summary

We wrote the Lexer to be as simple as possible. From the $\eta$ specification, we wrote a JFlex file
using Prof. Myers' as a reference.
Where conflicts arose, we opted to rely on Java's built-in data types as much as possible (e.g.
`codePoint`, unsigned
`Long`s).
The JFlex file uses sealed interfaces to manage the Token hierarchy.
We wrote the CLI using PicoCLI, which sits on a thin wrapper which calls the lexer on the input
stream and prints each token to an output stream.

## Specification

When lexing `"_bonix"`, the lexer returns `"_"` and then `"id bonix"`.
This is intentional (Ed); we chose to have the parser will raise the alarm, not the lexer, to keep
the lexer simple.

## Design and Implementation

### Lexer

Each different token variant is a record class that extends the sealed `Token`
interface.
This allows us to granularly specify what attributes the different tokens have
while letting us take
advantage of modern Java's exhaustiveness checker (and pattern matching).
Token types were extracted from the $\eta$ specification. We decided to keep the lexer as simple
as possible and forward most complexity to the parser.

### Architecture

We used PicoCLI to set up the CLI. Wrapper code around PicoCLI lives in
`CliOptions.java`, which
tracks what options the user specifies through the CLI.
The CLI's business logic lives in `CliController.java` (decides which branch to
execute based on the
options).
We used JFlex to generate our lexer. The specification lives in
`src/main/jflex/lexer.jflex`.
The `CliController` directly instantiates a Lexer on the input stream and writes
token-by-token the
lexed output, breaking on error.

### Code design

#### Maybe

In order to eliminate Null-Pointer Exceptions, we have decided to copy over the `Maybe` monad from
CS2112 into our project. Ironically, our use of JFlex precludes the lexer from `Maybe` (since the
generated code wouldn't handle the NoMaybeException, and extending JFlex's code generation is not a
worthwhile endeavor).

#### Token Type Hierarchy

The `Token` sealed interface allows us to specify precisely what attributes each lexeme stores
depending on token type.
Crucially, it also allows us to easily customize `toString()` behavior, which heavily simplifies and
modularizes the implementation of the lexing-only mode. Each token type is a record that extends
`Token`. A few special token types, such as the `CharacterLiteral` or `StringLiteral` have a few
other methods (i.e. for escaping characters).

Unfortunately, sealed interfaces don't allow default implementations for the `toString()` method.
So, we defined an inherited `String locationNameAsString()` default method in the interface and have
each token type override their `toString()` method with `locationAsString` accordingly.

#### Number Tokens

The $\eta$ specification gives the valid range of integers as numbers
between $-2^{63}$ and $2^{63}-1$. Since the lexer will interpret all `-` symbols
as separate tokens, we need a data type for integer tokens that can hold numbers
between $0$ and $2^{63}$ inclusive.

The `long` primitive in Java is able to hold numbers up to $2^{63}-1$, which is
one less than what we need. Fortunately, the Java standard library has methods
in the `Long` class to treat the `long` type as a 64-bit unsigned integer. This
gives us room to use the `long` primitive, saving us space and time as compared
to using `BigInt` or `String` to store numbers.

For numbers too large to be stored in `long` after lexing, we catch such
errors in the lexer and represent them with a special
`NAN` token. This follows the principle of lexing as much as possible and
allowing the parser to decide whether lexed constructs are valid in $\eta$.

### Programming

We implemented our Lexer bottom-up; first defining the tokens and then writing the states.
This made it easier to keep track of what tokens we still had to handle.
Afterwards, writing the states was comparatively simpler, since
we just needed to focus on handling lexing errors.

### Data structures

We used a StringBuilder to handle special characters while scanning strings.

### Algorithms and implementation challenges

Much of the difficulty for this stage of the assignment centered on
bootstrapping the repository
with an efficient structure and good tooling to make future projects easier.

Codepoints were used to handle Unicode rather than chars.

## Testing

We decided to test our lexer in two ways:

1. Validating the file output when running our program with the `--lex`
   command-line option. This will test the lexer as it is seen by the user.
2. Validating the Java objects representing the lexed tokens. This will test
   that tokens are generated as objects in our internal token types as expected.

We created our test cases as `.eta` files, then manually generated ground-truth
for each test case in the form of correct `.lexedsol` files and correct
`ArrayLists` of `Token` objects in `tests/resources/examples`.

We wrote our own test harness in `tests/resources/examples` rather than using the given `eth` test
harness to maximize testing flexibility and minimize the possibility of confusing tests
given to us with tests we wrote ourselves.

We wrote our test cases to cover as wide a range as possible of both valid
tokens and edge cases. The purpose of each test case should be
related to the name of the test in `tests/resources/examples`.

Of note were the complex test cases on escape handling in characters in strings,
whether they be a simple `\n` or an invalid hex code. These test cases passed
through making lexing more vigilant.

We also discovered through testing that the lexer would continue to output lexed tokens despite
having already encountered an error. To remedy this (since the `eth` test cases output the error and
then stop),
we created an error state in the lexer (like a dead state in a DFA) that prevents it from doing any
action once it
encounters an error, ensuring that if an error is encountered, the last token is a `LexError` token.

## Work plan

We broke the assignment into three main tasks:

1. Environment work (writing the Dockerfile, CLI, and test harness;
   starting/bootstrapping the
   repo)
2. Writing the lexer (i.e. using a lexer generator)
3. Identifying ambiguities and writing corresponding tests

Beginning step 2 depends on the partial completion of step 1. After these
initial blocks of work, the rest of
the project can be completed independently; the lexer is updated as tests are
made, and the Dockerfile for Java 25 is made to work with the given `eth` test
harness.

With this in mind, we decided to complete the
majority of the initial work in work sessions where 3-4
members were physically present in the same room. This allowed us to
pair-program the core parts of the assignment so that all group members are
capable of working on their own time.

These initial sessions consisted of:

- Bootstrapping the repo with Java 25, Gradle, JFlex, CUP, and
  PicoCLI.
- Combing through the eta specification and added all the
  token types into a Google document.
- Creating a skeleton flex file based on Prof. Myers' flex file as a
  reference, then filling it in

## AI usage

We used ChatGPT and Claude Code to write our Dockerfile. We chose to do this
because the validity of a Dockerfile is easily verified (just build
and run it!) and writing it is not particularly interesting or challenging
compared to the rest of the program.

## Known problems

N/A

## Comments

N/A

## Important Information

## Part One: Portsmouth

Adam Hoskin was fourteen when the tornado killed his parents. He didn't remember it. The event
existed in his memory as a complete blank—a white page he couldn't see through no matter how hard he
tried. People told him later that he'd been in the basement when it happened, that the house had
collapsed in a way that left him alive, that they'd pulled him out sixteen hours later still holding
a pencil. He had no reason to doubt any of this, but he also couldn't verify it. The tornado was
just a fact, immutable and opaque, separating his life into before and after.

What followed were three years of moving between temporary shelters. A week with a distant aunt in
Dover. A month in a group home in Manchester. Several months sleeping in the back of a gymnasium
after a teacher found him studying in an equipment closet. Adam learned to keep everything that
mattered in his head. He ate when food appeared. He slept when beds were offered. But he studied
every night, regardless of where the night found him, because mathematics was the only thing that
couldn't be taken away.

The teachers at Portsmouth Central noticed eventually. While other students struggled through basic
algebra, Adam was working through calculus texts he'd found in the library. He had a way of
approaching problems that was systematic and efficient, unwilling to accept explanations that didn't
make complete sense. One teacher in particular—Lord Mazzacane, who taught physical education and
coached a mediocre tennis team—saw something in Adam that seemed worth preserving.

Lord Mazzacane had been, in his earlier years, an active member of New Hampster's most secret
political societies. These were not the public political parties that appeared in newspapers and
held rallies. These were older organizations, groups that traced their origins back centuries,
dedicated to defending against threats most people didn't know existed. The primary threat they
monitored was a cannibalistic elite—not literal consumption, Mazzacane had explained to Adam years
later, but something worse. A system in which the brightest children were identified early, tracked
through their development, and then sent to die in rituals designed to harvest their potential. The
deaths were disguised as accidents, as disappearances, as tragedies that happened to unfortunate
families. But they were systematic, and they served a purpose: ensuring that intelligence never
accumulated in the general population, that no one ever became smart enough or capable enough to
threaten the existing order.

Mazzacane had left the societies after they failed to prevent a major purge in the early 2000s. Too
many children lost, too many families destroyed, and the societies had been powerless to stop it.
He'd taken a job teaching at Portsmouth Central and tried to forget what he knew about how the world
actually worked.

Then he met Adam Hoskin, an orphaned kid with no resources and extraordinary mathematical ability,
exactly the kind of child the system was designed to eliminate. Mazzacane made some calls to old
contacts he hadn't spoken to in years. Six weeks later, Adam received a letter from the Rye School
for Gifted Children offering full scholarship.

It was the first permanent thing that had happened to Adam since the tornado.

## Part Two: Rye

The Rye School had facilities Adam had only read about in textbooks—laboratories with equipment that
cost more than houses, libraries with primary sources dating back centuries, entire buildings
dedicated to experimental physics. The students came from families with old money and connections
that would matter for generations. They knew how to navigate social hierarchies Adam didn't
understand and didn't care to learn.

Adam found the third-floor laboratory and claimed a corner workspace where no one bothered him. He
attended his required classes and spent every other available hour working on problems that
interested him—topological mathematics, theoretical physics, the intersection of formal systems and
ritual practice.

Lord Zou taught advanced mathematics and supervised independent research projects. He'd been
Mazzacane's college roommate decades ago, back when both men still believed that intelligence and
conviction could change fundamental things about the world. Zou had gone into academia instead of
politics, pursuing work that existed at the edges of respectable mathematics—applications of group
theory to binding rituals, topological approaches to summoning circles, formal proofs of properties
that most mathematicians refused to acknowledge existed. His papers appeared in obscure journals
with tiny readerships. The university tolerated him because his work was rigorous, even if it was
strange.

Zou took an immediate interest in Adam. He saw the same thing Mazzacane had seen—a mind that
approached problems systematically, that refused to accept answers that didn't make complete sense,
that could be shaped into something extraordinary if given the right guidance and enough time.

Under Zou's supervision, Adam learned to construct ritual frameworks with mathematical precision. He
learned pre-Socratic Greek because certain grammatical structures contained properties useful for
specific types of formal work. He learned how to inscribe diagrams that functioned simultaneously as
proofs and as active constructions. To the other students, he became the quiet kid who was always in
the lab working on incomprehensible projects.

Tyler White was one of the few who bothered to talk to him.

Tyler came from old Connecticut money—his family had fled north during the annexation forty years
earlier and had prospered in New Hampster. He was smart without being obsessive about it, social
without being shallow, genuinely interested in mathematics rather than just interested in
maintaining his grade point average. He and Adam ended up in the same advanced seminar and
occasionally worked through problem sets together. Tyler would stop by Adam's lab space sometimes
and they'd discuss whatever Tyler was working on. It was a casual friendship built on proximity and
mutual respect.

Tyler's final project was on Critter Theory—a branch of mathematics dealing with how simple abstract
representations of life functioned under specific behavioral rules. You could model basic organisms
as programs following simple algorithms, then study how complex emergent behavior arose from those
simple foundations. It was elegant theoretical work with no obvious practical applications.

Tyler's paper was competent. He'd developed a novel approach to modeling population dynamics and had
some interesting results about stability conditions. His advisor praised it. The few students who
read it thought it was solid work.

Three days after Tyler submitted the paper, he disappeared.

His room was empty. His belongings were untouched. He'd simply stopped existing. The school
contacted his family. His family contacted authorities. Investigators looked into it and found
nothing—no body, no note, no indication of where Tyler had gone or why.

Then Tyler's study partner disappeared. Then the graduate student who'd helped with computational
work. Then his advisor. Over three months, everyone closely involved with Tyler's research stopped
existing.

The authorities brought in investigators from the capital. The case stayed open for six months, then
gradually got filed away as unsolved. Students sometimes ran away. People sometimes vanished.
Without bodies or evidence, there was nothing to investigate.

Adam said nothing about what he'd noticed in Tyler's paper.

## Part Three: The Code

Adam had read Tyler's Critter Theory paper carefully when it first came out. Tyler had asked him to
look it over before submission, and Adam had spent an evening going through it page by page. The
mathematics was sound. The conclusions were reasonable. But there was something strange about the
notation.

Certain subscripts didn't match standard conventions. They looked like mathematical indices but they
were slightly off, formatted in a way that seemed deliberate. Adam had noticed it but hadn't
mentioned it—partly because he wasn't sure it meant anything, partly because some instinct he
couldn't name told him that drawing attention to the anomaly might be dangerous.

After Tyler disappeared, Adam pulled out his annotated copy and looked at it again. The subscripts
were definitely wrong. More than that, they were consistent in their wrongness—the same symbols
appearing in the same patterns across multiple pages.

It took Adam three weeks to recognize them as Homeric Greek letters rendered in a modern font. Once
he saw it, the pattern became obvious. The letters formed sequences that had nothing to do with the
mathematics they were embedded in.

Adam spent another month working through possible interpretations. The sequences could be a cipher,
but they didn't match any standard encoding system. They could be random, but they were too
consistent for that. They could be a reference to something external, but there was no obvious key.

He tried treating them as a code, mapping each letter to various alphabets and numeral systems.
Nothing worked. He tried frequency analysis, pattern matching, every cryptographic technique he
could find in the library. Nothing produced anything intelligible.

It was Lord Mazzacane who gave him the final piece, though not intentionally. Mazzacane had stopped
by Adam's lab space one evening and found him surrounded by papers covered in Greek letters. He'd
asked what Adam was working on, and Adam had explained about the strange notation in Tyler's paper.

Mazzacane had looked at the sequences for a long moment, then said something Adam almost missed. The
old library system in Connecticut, before the annexation, had used Homeric Greek for certain
archival codes. Rare materials, restricted collections, things the libraries wanted catalogued but
didn't want easily accessible. The system had been abandoned when Connecticut was absorbed into New
Hampster, and most of the old libraries had been destroyed or left to decay.

Adam had thanked him and gone back to work. Three hours later, he'd cracked the code.

The sequences weren't a cipher. They were a direct library reference: location codes for the old
Connecticut archival system. Tyler had found something in a restricted collection and hidden the
reference in his mathematics paper, encoding it in a way that only someone who knew both Homeric
Greek and pre-annexation library systems would recognize.

The final sequence translated to: **Dudleytown Regional Archive, Restricted Collection, Item 473**.

Adam didn't tell anyone what he'd found. Tyler had hidden the reference for a reason. Everyone who'd
understood Tyler's work had disappeared. Whatever was in that archive was dangerous enough that
people were being killed to protect it.

But Adam couldn't leave it alone. Some problems demanded solutions regardless of the personal cost.

## Part Four: Dudleytown

It took Adam six months to arrange the trip. He needed time away from Rye that wouldn't raise
questions, needed transportation to abandoned territory in what had been Connecticut, needed to do
all of this without leaving a trail that might be noticed.

He told Lord Zou he was taking a research sabbatical to work on his dissertation. Zou approved it
without asking many questions—Adam had always been self-directed, and the dissertation work he'd
been doing was obscure enough that working off-campus made sense.

Adam borrowed a car from another graduate student, drove south through checkpoints that barely
registered his existence, and followed old maps to territory that had been formally abandoned
decades ago.

Dudleytown had a reputation. People said it was cursed, that families who'd lived there had been
destroyed by misfortune, that the land itself was poisoned. The reality was more prosaic—the town
had been economically unviable after the annexation, and the population had gradually left for
better opportunities elsewhere. What remained was a ghost town, buildings collapsing slowly into the
forest, roads overgrown, everything being reclaimed by the natural world.

The library had been underground, built into a hillside to protect the collections from weather.
Adam found it by following Tyler's encoded directions—three hundred meters northeast of where the
old church foundation should be, down a slope, under the remains of what had been the main reading
room.

The structure was mostly intact. The entrance had collapsed, but there was a gap large enough to
squeeze through. Inside, the air smelled like mold and old paper. Shelves lined the walls, most of
them empty or holding books that had degraded into pulp. But in the back, in a section marked "
Restricted—Archival Use Only," Adam found what he was looking for.

Item 473 was a notebook with a golden cover, preserved in a sealed case that had protected it from
the decay that had claimed everything else. The cover had a single embossed initial: **D**.

Adam removed the notebook carefully, wrapped it in cloth, and carried it back to the car. He didn't
open it until he was back in his apartment in Rye, doors locked, curtains drawn.

Then he read the Duffield Files.

## Part Five: The System

The notebook was formatted like a technical manual—neat paragraphs, numbered sections, clinical
language describing a system for maintaining oligarchical control. The author, identified only as
David Duffield in a small notation on the first page, wrote with detached precision about how to
construct a stable elite governance structure.

The core principle was simple: intelligence was the primary threat to any entrenched power
structure. Smart people asked questions, recognized patterns, understood how systems worked and how
they could be changed. Therefore, any sustainable elite system required careful management of
intelligence in the general population.

Children would be tested from birth. The brightest would be identified early and tracked through
their development. Duffield's system included detailed protocols for assessment—standardized tests,
teacher evaluations, behavioral monitoring, everything necessary to identify children who might pose
future threats.

When identified children reached a certain threshold of capability, they would be offered a choice:
join the elite as administrators and enforcers, or be eliminated.

The elimination was described in extensive detail. Selected children would be sent to die in
carefully orchestrated incidents—accidents, disappearances, sudden illnesses. The deaths served
multiple purposes: removing potential threats, demonstrating the consequences of resistance to those
who chose to join the elite, and providing what Duffield called "harvested potential." This last
point was elaborated in a section that described quasi-magical rituals performed at the moment of
death, ceremonies designed to capture and transfer some essence of the child's capability to the
elite who orchestrated the killing.

Duffield was clear that this wasn't literal cannibalism—the elite weren't eating bodies. But they
were consuming something, harvesting something from the deaths they orchestrated, using ritual
frameworks to extract and absorb whatever made these children valuable in the first place.

The notebook went further, describing mechanisms for maintaining the system. Information would be
carefully controlled through media ownership and educational curriculum design. Dissent would be
managed through strategic disappearances and public relations campaigns. And most importantly, the
general population would be kept docile through what Duffield called "cognitive suppression
protocols."

This section described a gas—a chemical compound that could be released into public spaces, into
ventilation systems, into anywhere large numbers of people congregated. The gas didn't kill. It
didn't obviously harm. What it did was suppress certain types of critical thinking, making it harder
for people to recognize patterns, to question authority, to connect disparate pieces of information
into coherent understanding. People exposed to the gas could still function normally in most ways.
They could work, socialize, maintain relationships. But they couldn't think clearly about systemic
problems. They couldn't organize effective resistance. They couldn't recognize that the world they
lived in had been deliberately constructed to keep them powerless.

The gas had been tested extensively, according to Duffield's notes. It worked. It was safe enough
for long-term exposure. And it could be deployed on a scale large enough to affect entire
populations.

The final sections of the notebook explained why New Hampster was the ideal testing ground for full
implementation. The demographics were right—diverse enough for meaningful data, small enough to
control. The history was right—generations of economic instability had conditioned the population to
accept hierarchy. The geography was right—isolated enough for experimentation, connected enough to
scale if successful.

The notebook made clear that the system wasn't theoretical. It was operational. And the recent
invasion by Ithaca wasn't an invasion at all—it was a consolidation, bringing New Hampster fully
under the control of the elite structures Duffield represented.

Adam read the notebook three times. Then he sat in his apartment for a long time, thinking about
Tyler White and eight other people who had died for discovering this, thinking about what it meant
that the world actually worked this way, thinking about what he was supposed to do with information
that had already gotten nine people killed.

He couldn't go to the authorities—the notebook made clear that the authorities were either part of
the system or powerless against it. He couldn't publish it openly—he'd be disappeared before it
reached any meaningful audience. He couldn't just ignore it—some truths, once known, created
obligations.

Adam put the notebook in a safe place and went back to his life. He finished his dissertation. He
graduated with a PhD in Applied Theoretical Mathematics. He was offered a junior faculty position at
Rye and accepted it.

And he waited, trying to figure out what to do with the truth Tyler White had died to expose.

## Part Six: Kyle

Adam met Kyle two years later at a university social function he'd been required to attend. Kyle
worked as an investigator for the New Hampster Internal Security Bureau, which was being reorganized
under Ithacan oversight. He was pleasant enough, moderately intelligent, the kind of person who
approached problems methodically if not brilliantly.

They started talking. Kyle mentioned he was still working on some old cases, including the Tyler
White disappearances. Adam mentioned he'd known Tyler at Rye. Kyle asked if they could discuss it
sometime. Adam agreed.

It became a regular thing. Kyle would stop by Adam's office and they'd talk about the case, about
the strange pattern of disappearances, about theories that went nowhere. Kyle seemed genuinely
invested in solving it, even though the case had been officially closed years ago.

Six months later, they were dating. A year after that, they were married.

It was a practical decision more than a romantic one. Adam found Kyle's company tolerable,
appreciated having someone to talk to who wasn't a colleague or a student, valued the stability of a
defined relationship. Kyle seemed to feel similarly. They had compatible routines and complementary
approaches to problems. Marriage simplified logistics and provided certain legal protections.

The ceremony was brief. They moved into a small house near campus and settled into a comfortable
pattern. Kyle worked his cases. Adam taught his classes and worked on research. They had dinner
together most evenings and maintained a relationship that was stable if not particularly passionate.

Adam never told Kyle about the Duffield Files.

It wasn't that he didn't trust Kyle exactly. It was that Kyle worked for the Internal Security
Bureau, which was now effectively an Ithacan organization, and the notebook made clear that Ithaca
was part of the system Duffield had designed. Telling Kyle would mean either putting Kyle in danger
or potentially revealing the notebook's existence to the exact people who'd killed to keep it
hidden.

So Adam kept that part of his life separate. Kyle knew he'd known Tyler White. Kyle didn't know Adam
had solved Tyler's code, had traveled to Dudleytown, had the notebook locked in a safe in his
university office.

They lived together for three years. It was a quiet life, stable and uneventful. Adam taught
calculus to undergraduates and supervised graduate research. Kyle investigated cases that rarely
went anywhere. They existed in parallel, sharing a house and a legal relationship but fundamentally
separate in the ways that mattered.

Then Adam met Cam Mazzacane.

## Part Seven: Cam

Cam was Lord Mazzacane's son, and he'd inherited his father's understanding that the world was worse
than most people knew. He was in his mid-twenties, working officially as a communications security
consultant for an Ithacan contractor, but his real work was something else entirely.

Cam had taken the old political societies his father had abandoned and rebuilt them into something
more effective. He'd recruited carefully—people with technical skills, people with access to
information systems, people who understood operational security and could work without leaving
traces. The coalition he'd built was small but capable, dedicated to exposing the kind of systematic
evil that operated behind legitimate institutions.

He came to Adam's office one afternoon and introduced himself. His father had told him about Adam
years ago—the brilliant student from Portsmouth who'd been sent to Rye, who'd studied with Lord Zou,
who had the kind of mind that could see patterns other people missed.

They talked for three hours that first meeting. Cam explained what he'd built, what he knew about
the systems of control operating in New Hampster and beyond, what he was trying to do about it. Adam
listened and evaluated and eventually decided that Cam was legitimate, that the coalition was real,
that this might be the answer to the problem he'd been carrying for seven years.

Adam told him about the Duffield Files.

Cam's reaction was immediate and focused. He wanted to see the notebook. He wanted to verify it. And
if it was real, he wanted to release it in a way that couldn't be suppressed.

Adam gave him access to the notebook. Cam spent two weeks analyzing it, cross-referencing details
with information his coalition had gathered from other sources, verifying that what Duffield
described matched patterns they'd independently observed.

Then Cam explained his plan.

He'd built a distributed network of encrypted relays and anonymous servers spread across multiple
jurisdictions. If Adam gave him the Duffield Files, Cam could release them simultaneously across
hundreds of platforms—news sites, social media, forums, everywhere people might see them. No single
authority would be able to suppress all the copies. The information would spread faster than it
could be contained.

But once they did this, there would be consequences. Ithaca would come for everyone involved. They'd
be identified eventually, arrested, tried under whatever legal framework justified removing them
from circulation. Cam and his coalition understood this and accepted it. The question was whether
Adam accepted it.

Adam thought about Tyler White and eight other people who'd died for this information. He thought
about the system Duffield had designed, the children being harvested, the gas being released to keep
populations docile. He thought about his quiet life teaching calculus and going home to Kyle, the
comfortable stability he'd built in the seven years since finding the notebook.

Then he told Cam to do it.

## Part Eight: The Release

The Duffield Files went public on a Thursday morning in March.

They appeared everywhere simultaneously—major news sites, independent blogs, social platforms,
forums dedicated to conspiracy theories and forums dedicated to serious journalism, servers with
clear ownership and servers that couldn't be traced. The files were accompanied by detailed analysis
explaining what they contained, explaining the system Duffield had designed, explaining how Tyler
White and eight others had died to keep this information hidden.

The reaction was immediate and chaotic.

Ithacan authorities issued denials within hours. The files were sophisticated forgeries, they said.
Fabricated documents designed to destabilize legitimate governance. There was no David Duffield.
There was no systematic harvesting of children. There was no cognitive suppression gas. There was
only misinformation spread by hostile elements.

But the files were too detailed to dismiss easily. They contained names, dates, specific locations.
They described rituals and victims and mechanisms that could be verified. Journalists started
investigating. People who'd lost family members to unexplained disappearances began asking questions
publicly. Whistleblowers came forward with corroborating information.

The narrative Ithaca had constructed started to fracture.

Adam watched it unfold from his office at Rye, monitoring news feeds and encrypted channels, waiting
for the inevitable response. Cam had warned him it would come quickly—within days, maybe a week. The
authorities would identify everyone involved in the release and move to contain the damage.

Kyle came home that evening and asked Adam if he'd seen the news about the Duffield Files.

Adam said yes, he'd seen it.

Kyle said it was crazy, the kind of thing conspiracy theorists invented to explain random tragedies.
Surely Adam didn't believe any of it was real.

Adam said he didn't know, that it seemed far-fetched but the documents looked detailed enough to
deserve investigation.

Kyle nodded and went back to watching television coverage of the story. He seemed unconcerned,
mildly interested in the spectacle but not particularly invested in whether it was true.

Adam watched his husband and understood with absolute clarity that Kyle would never be able to
understand what the Duffield Files meant, would never be capable of connecting the information into
coherent recognition of how the world actually worked. Whether this was because Kyle had been
exposed to the suppression gas or because Kyle was simply not capable of that kind of thinking, Adam
couldn't say. It didn't matter. The result was the same.

The authorities came three days later, at dawn. Ithacan security forces, polite and professional.
They had a warrant for Adam's arrest on charges of disseminating classified materials and conspiracy
to undermine public order.

Kyle was still sleeping when they took Adam away. Adam didn't wake him. There was nothing Kyle could
do, and explaining would only create complications.

They brought Adam to a detention facility, separated him from other prisoners, gave him a small cell
with a bed and some books on approved subjects. He'd expected this. Cam had warned him this would
happen.

What he hadn't expected was the news that came two weeks later.

## Part Nine: Kyle

A guard informed Adam that his husband had requested a meeting.

They brought Adam to a visitation room with glass between them. Kyle sat on the other side, looking
tired and confused.

Kyle picked up the phone. Adam picked up his side.

Kyle said he needed to explain something. He'd been assigned to investigate Adam, to get close to
him, to find out if Adam knew anything about the Tyler White case. The marriage had been part of the
assignment. He was supposed to gain Adam's trust, get access to information, report back to his
superiors.

But somewhere along the way it had stopped being just an assignment. He'd actually started to care
about Adam, had actually wanted the marriage to be real. When the Duffield Files were released and
his superiors asked if Adam could have been involved, Kyle had said no, definitely not, Adam was a
mathematics professor who barely paid attention to politics.

Kyle had lied to protect him. He'd filed reports saying Adam was clean, had no connection to the
files, wasn't worth investigating. But the authorities had connected Adam to the release anyway
through other means—tracking server access, analyzing the network Cam had built, following trails
Kyle hadn't even known to look for.

Now Kyle was being charged with obstruction and failure to properly investigate a suspect. He'd
probably lose his job. He might face criminal charges himself.

Kyle wanted Adam to know he was sorry. Sorry for the deception, sorry for not being smart enough to
see what was happening, sorry for being useless when it actually mattered.

Adam listened to all of this through the phone. He looked at Kyle's face on the other side of the
glass—earnest, confused, trying to do the right thing without really understanding what the right
thing was.

Adam told Kyle it was fine, that he understood, that Kyle had made reasonable choices given what
he'd known.

Kyle asked if there was anything he could do to help.

Adam said no, there wasn't. The case was clear. The evidence was overwhelming. There was nothing
Kyle could do that would change the outcome.

They sat in silence for a minute. Then the guard signaled that time was up. Kyle stood, hesitated
like he wanted to say something else, then walked toward the exit.

Adam never saw him again.

Three weeks later, a guard informed Adam that Kyle had been transferred to a high-security facility
for political prisoners. There had been some kind of incident—details were classified—and Kyle had
been killed.

Adam sat in his cell and processed this information. Kyle was dead. The person he'd been married to
for three years, the person who'd lied to him and then tried to protect him, was dead. Adam felt
something about this but couldn't identify what exactly. Grief seemed too simple. Anger seemed
pointless.

Mostly he felt alone.

## Part Ten: The Trial

Adam's trial was brief and procedural. The evidence was clear—he had obtained classified materials
and participated in their dissemination. The prosecutor presented server logs, testimony from people
who'd seen Adam meeting with Cam, analysis of the network used to release the files.

Adam's court-appointed lawyer argued that Adam had acted from moral conviction rather than malicious
intent, that the materials he'd released were matters of public interest, that prosecuting someone
for exposing systematic abuse was itself an abuse of the legal system.

The judge was unmoved. Intent was irrelevant under Ithacan law. Adam Hoskin had violated Provincial
Security Statute 47-B. The sentence was life imprisonment without possibility of parole.

Cam Mazzacane was tried separately and received the same sentence. The other members of his
coalition were arrested and tried over the following months. Some received life sentences. Some
received shorter terms. One was killed during arrest in circumstances the authorities described as "
resisting detention."

Adam was transferred to a long-term facility designed for political prisoners. The cell was small
but clean. He was given books on approved subjects and limited visitation rights. His lawyer filed
appeals that went nowhere. The conviction stood. Adam would spend the rest of his life in prison.

He settled into the routine. Meals at fixed times, exercise in a small yard, hours alone in the cell
reading mathematics texts that had nothing to do with anything that mattered. Other prisoners were
kept separate—the facility was designed to prevent organization, to ensure that political prisoners
remained isolated.

Six weeks into his sentence, a doctor informed him he was pregnant.

Adam stared at the doctor, processing this information. He thought back over the past months—the
exhaustion he'd attributed to stress, the nausea he'd ignored, the physical changes he hadn't paid
attention to because everything else was falling apart. It had been seven months since he'd last
seen Kyle. The timing made sense.

The doctor said the prison was required to provide medical care during pregnancy. Adam would be
monitored regularly. When the time came, he'd be transferred to a medical facility for the birth.
After that, the child would need a guardian.

Adam asked if he could designate someone. The doctor said yes, within reason. Family members were
preferred, but other arrangements could be made if properly documented.

Adam thought about Lord Zou, exiled to some location no one would specify, impossible to reach. He
thought about Lord Mazzacane, who was old now and dealing with his own son's imprisonment. He
thought about Cam, who was in a cell somewhere in this same facility, who'd built a coalition
dedicated to fighting the exact system that had led to this moment.

Adam designated Cam Mazzacane as guardian.

The authorities approved it. Cam was a prisoner, yes, but he had no violent offenses on his record.
He was educated, capable, had family connections and resources. As far as the authorities were
concerned, he was an acceptable choice.

Two months later, Adam went into labor.

## Part Eleven: Bo Nix

They transferred Adam to the medical wing of the facility. The room was clean and monitored by
cameras. A doctor and two nurses managed the process with professional detachment.

The labor took eight hours. Adam had read about what to expect but reading about something and
experiencing it were different. The pain was significant. The exhaustion was comprehensive. But at
3:17 in the morning, the child was born.

The doctor placed the baby on Adam's chest. He was small and made sounds like questions. Adam held
his son and felt something open inside him—not breaking but expanding, a space he hadn't known
existed suddenly filling with something he couldn't name.

The baby needed a name. Adam thought about the world his son was being born into—a world where the
Duffield Files were public knowledge, where the systems of control had been exposed but not yet
dismantled, where Ithaca's authority was fracturing but still dangerous. A world in darkness, but
maybe moving toward something better.

Bo Nix. The name came to Adam without extensive deliberation. It felt right—short, simple, strong
enough to carry whatever future this child would build.

The medical staff gave Adam ten minutes with his son. Then they took Bo to the nursery and returned
Adam to his cell.

Three weeks later, Cam came to visit.

They met in a visitation room with glass between them. Cam held Bo carefully, supporting the
infant's head the way the prison's childcare staff had shown him. Bo was asleep.

Cam said the coalition had arranged everything. He couldn't raise Bo personally—he was in prison—but
his network was still functional. People loyal to what they'd been trying to do, people who
understood what the Duffield Files meant and why exposing them had been worth the cost. They'd take
care of Bo. They'd raise him safely, teach him what he needed to know, bring him to visit regularly.

Adam pressed his hand against the glass. He looked at his son and thought about everything that had
led to this moment. The tornado that had taken his parents. The years of instability and temporary
shelter. Tyler White disappearing after hiding a code in a mathematics paper. Seven years of
carrying the Duffield Files alone. The decision to give them to Cam. Kyle's clumsy attempt at
protection and subsequent death. The trial, the conviction, the life sentence.

Everything had been terrible. Everything had been loss and displacement and violence taking away
anything that mattered.

Except this. This small person sleeping in Cam's arms, unaware of the prison, unaware of his father
on the other side of the glass, unaware of everything except warmth and safety.

Bo Nix was the only good thing that had come from any of it.

Cam said he'd bring Bo back every month. Adam wouldn't miss his son's life. The coalition would make
sure of that.

Adam nodded. He couldn't speak.

The visit ended. Cam stood, adjusted his hold on Bo, and walked toward the exit. Adam watched them
go—his son, the person he'd designated to protect him, both of them walking into a future Adam would
never be part of except through glass and brief monthly visits.

The door closed. Adam was alone again.

He sat in the visitation room for a long time after that, thinking about his life. Fourteen years
old and orphaned by a tornado he couldn't remember. Three years of uncertain shelter and temporary
homes. Six years at Rye learning mathematics and ritual practice from teachers who recognized
something worth preserving. Two years carrying the Duffield Files alone, trying to figure out what
to do with information that had gotten nine people killed. Three years married to someone who'd been
assigned to investigate him and had tried, inadequately, to protect him. Seven months in prison
waiting for trial. And now this—life imprisonment, permanent separation from the only good thing
he'd ever created.

It was a terrible accounting. Measured objectively, Adam's life had been a series of losses
interrupted by brief periods of stability that always ended in violence or displacement. Everything
he'd valued had been taken. Everyone he'd connected with had been removed or destroyed.

Except Bo.

Bo Nix existed. Bo would grow up knowing the truth about the Duffield Files, would be raised by
people who understood what that truth meant, would have opportunities Adam had never had. Bo would
visit every month and Adam would watch him grow through glass, would see him learn to walk and speak
and ask questions, would witness his son becoming someone who might—eventually, possibly—make the
terrible accounting of Adam's life add up to something meaningful.

It wasn't much. It wasn't fair. It wasn't what Adam would have chosen if he'd had any choice in the
matter.

But it was enough.

Adam Hoskin returned to his cell and began the work of waiting. He would wait for decades, watching
his son grow through glass, hoping that Bo would build something better from the ruins of the system
Adam had helped expose.

It was all he had. It would have to be enough.

---
**End of Volume I**