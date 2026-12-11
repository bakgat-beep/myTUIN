Garden Planner & Manager — Decision Log

Document: docs/DECISION_LOG.md
Version: 0.1
Status: Working specification
Last updated: August 2026

1. Purpose

This document records important product, architectural, data, UX, and development decisions for the Garden Planner & Manager project.

The purpose is to preserve the reasoning behind decisions so that:

future development does not accidentally contradict established decisions;

future chats can quickly understand the project's history;

architectural decisions can be revisited deliberately rather than accidentally;

new modules can be developed consistently;

the project can evolve without repeatedly re-litigating settled questions.


This document should record decisions and their rationale, not duplicate the full technical specifications contained in other project documents.


---

2. How to use this document

A decision should be added when it is significant enough that a future developer could reasonably ask:

> "Why did we build it this way?"



Examples include:

choosing a particular architectural approach;

deciding that a piece of data belongs to one entity rather than another;

deciding that something belongs in V1 or later;

deciding that data must be preserved in a particular way;

deciding that a module must remain independent;

deciding how localisation works;

deciding how recommendations are represented;

deliberately rejecting an otherwise plausible approach.


Minor implementation choices do not need to be recorded here.


---

3. Decision status

Each decision should have one of the following statuses:

Accepted

The decision is currently part of the project specification.

Provisional

The decision is currently preferred but may reasonably change during implementation.

Superseded

A newer decision has replaced it.

Rejected

The approach was considered and deliberately rejected.

Deferred

The question has been recognised but deliberately postponed.


---

4. Decision format

New decisions should use this structure:

Decision ID: DEC-XXX
Date: YYYY-MM-DD
Status: Accepted / Provisional / Superseded / Rejected / Deferred
Area: Product / Architecture / Data / UX / Development / Other

Decision

What was decided.

Rationale

Why it was decided.

Consequences

What this decision means for the project.

Related documents

Which project documents contain the detailed implementation/specification.

Supersedes

Any previous decision that this replaces.


---

5. Product decisions

DEC-001 — The application is a Garden Planner & Manager

Date: August 2026
Status: Accepted
Area: Product

Decision

The product will be developed as a broader Garden Planner & Manager, rather than merely a planting calendar or task/reminder application.

The product should ultimately support a gardener in:

understanding their garden;

planning;

recording what actually happens;

observing outcomes;

learning from those outcomes;

making better future decisions.


Rationale

The project's value comes from connecting planning, action, observation, history and knowledge rather than treating them as unrelated features.

Consequences

V1 must establish a foundation capable of supporting the broader product.

Future modules should be able to build on the core data and workflows without requiring the core product to be redesigned.

Related documents

docs/PROJECT_OVERVIEW.md

docs/V1_SCOPE.md

docs/DATA_MODEL.md

docs/vocabularies/CORE_VOCABULARIES.md



---

6. Core product decisions

DEC-002 — V1 must prioritise a reliable core product

Date: August 2026
Status: Accepted
Area: Product

Decision

V1 will prioritise delivering a small, reliable core product rather than attempting to deliver the complete long-term Garden Planner & Manager vision.

The core product must remain useful independently of future modules.

Rationale

A broad product can easily become fragile if too many features are introduced simultaneously.

The core gardening workflow should therefore be stabilised before optional complexity is added.

Consequences

Future features may be deferred even if they are desirable.

The architecture must nevertheless leave appropriate extension points for future functionality.

Related documents

docs/V1_SCOPE.md

docs/CORE_ARCHITECTURE.md

docs/MODULE_ARCHITECTURE.md

docs/V1_IMPLEMENTATION_PLAN.md



---

DEC-003 — Future functionality must have minimal adverse impact on the core product

Date: August 2026
Status: Accepted
Area: Architecture / Product

Decision

Optional and future modules should be designed so that they have minimal adverse impact on:

core functionality;

core reliability;

core data;

core development;

core testing;

core UX.


Rationale

The project is expected to grow substantially.

Adding every future feature directly into the core would make the application increasingly fragile and difficult to maintain.

Consequences

New functionality should normally be implemented behind defined module/service boundaries.

Optional functionality should not become a prerequisite for basic gardening functionality unless explicitly intended.


---

7. Modularity decisions

DEC-004 — Features should be implemented as independently as reasonably practical

Date: August 2026
Status: Accepted
Area: Architecture

Decision

The application's functions should be separated into modules/components/services with clear responsibilities and interfaces.

Modules should be able to be:

developed;

tested;

modified;

replaced;

expanded


with minimal unnecessary changes to unrelated modules.

Rationale

The user specifically identified excessive cross-file coupling in another application as a major development problem.

The Garden Planner & Manager should avoid reproducing that pattern.

Consequences

The architecture should favour:

separation of concerns;

stable interfaces;

domain services;

repository abstractions;

feature modules;

dependency injection where useful;

focused responsibilities.


The architecture should not pursue modularity for its own sake.

Unnecessary abstraction and fragmentation should be avoided.

Related documents

docs/CORE_ARCHITECTURE.md

docs/MODULE_ARCHITECTURE.md

docs/V1_TECHNICAL_ARCHITECTURE.md

docs/CONTRIBUTION_AND_DEVELOPMENT_GUIDELINES.md



---

DEC-005 — Minimise blast radius

Date: August 2026
Status: Accepted
Area: Architecture / Development

Decision

A small change should not routinely require changes across large portions of the application.

The project should actively monitor the blast radius of changes.

Rationale

Large blast radii indicate excessive coupling and make development increasingly fragile.

Consequences

If implementing a small feature repeatedly requires unrelated screens, services and entities to change, the architecture should be reviewed rather than simply accepting the coupling.


---

8. Data decisions

DEC-006 — User data must survive future application versions

Date: August 2026
Status: Accepted
Area: Data

Decision

The data model must be designed so that user data created in V1 can be preserved through future application versions wherever reasonably possible.

This includes:

plans;

records;

observations;

history;

garden information;

plant information;

other meaningful user-generated data.


Rationale

The application's long-term value depends partly on accumulating gardening history.

A user should not lose years of information merely because the application has evolved.

Consequences

Database migrations are a first-class architectural concern.

Schema changes must be planned with backward compatibility and migration in mind.

Related documents

docs/DATA_MODEL.md

docs/DATA_MIGRATION_STRATEGY.md

docs/TESTING_STRATEGY.md



---

DEC-007 — Historical records are durable

Date: August 2026
Status: Accepted
Area: Data

Decision

Historical records should generally be treated as durable facts once recorded.

Changing current information must not silently rewrite historical records unless such behaviour is explicitly intended and documented.

Rationale

The application is intended to learn from what actually happened.

Historical integrity is therefore essential.

Consequences

The data model must distinguish appropriately between:

current state;

planned state;

actual historical events;

observations;

inferred information.



---

DEC-008 — Planned and actual events must remain distinct

Date: August 2026
Status: Accepted
Area: Data / Product

Decision

A plan is not evidence that an event actually occurred.

The application must distinguish between:

what was planned;

what was completed/recorded;

what was observed.


Rationale

A gardening plan can change.

If planned actions were automatically treated as historical facts, the application's history would become unreliable.

Consequences

Planning, task management and historical event recording must have clearly defined semantics.

This distinction must be protected by automated tests.


---

9. Canonical language decisions

DEC-009 — English is the canonical data language

Date: August 2026
Status: Accepted
Area: Data / Localisation

Decision

The underlying data model uses English canonical identifiers.

This includes:

entity identifiers;

controlled vocabulary identifiers;

relationship identifiers;

enum values;

machine-readable classifications;

import/export identifiers;

rule identifiers.


Rationale

A stable canonical language provides a consistent machine-readable data layer independent of user-facing language.

Consequences

Canonical identifiers must not change merely because the user changes language.

Related documents

docs/vocabularies/CORE_VOCABULARIES.md

docs/VOCABULARY_INDEX.md

docs/DATA_MODEL.md



---

DEC-010 — Localisation applies to the user experience, not the underlying data

Date: August 2026
Status: Accepted
Area: UX / Data

Decision

The application should eventually support multiple user-facing languages, including Afrikaans.

Localisation should affect:

labels;

descriptions;

instructions;

messages;

user-facing terminology;

other presentation content.


It should not change the underlying canonical data.

Rationale

The same garden data should remain structurally identical regardless of the user's language.

This also supports future import/export and interoperability.

Consequences

Translation resources must map user-facing text to stable canonical concepts.

The data model must not use translated strings as identifiers.


---

10. Knowledge and recommendation decisions

DEC-011 — Gardening knowledge is separate from user garden history

Date: August 2026
Status: Accepted
Area: Data / Knowledge

Decision

General gardening knowledge should be separated from an individual user's garden records.

For example:

General knowledge:

a plant's typical requirements;

environmental preferences;

known associations;

common problems.


User information:

what the user planted;

what happened;

what they observed;

what they tried;

what outcome occurred.


Rationale

The application must be able to distinguish general knowledge from individual experience.

Consequences

Knowledge should not overwrite user records.

User observations should not automatically become universal gardening facts.


---

DEC-012 — Recommendations must be explainable

Date: August 2026
Status: Accepted
Area: Product / Architecture

Decision

Recommendations should be accompanied by an understandable basis where practical.

The application should be able to distinguish:

known information;

inferred information;

assumptions;

uncertainty;

recommendation rationale.


Rationale

Gardening conditions are variable and often uncertain.

The application should help the user make decisions rather than present uncertain conclusions as unquestionable facts.

Consequences

Recommendation rules should retain enough information to explain why a recommendation was generated.


---

DEC-013 — Unknown information must remain distinguishable from negative information

Date: August 2026
Status: Accepted
Area: Data / Recommendations

Decision

The application must distinguish between:

known positive;

known negative;

unknown/not recorded;

uncertain/inferred where appropriate.


Rationale

For gardening, absence of information is not necessarily evidence of absence.

For example:

> "soil pH has not been tested"



is different from:

> "soil pH is known to be unsuitable."



Consequences

The data model and recommendation system must not treat missing information as a definitive negative unless explicitly specified by a rule.


---

11. V1 scope decisions

DEC-014 — V1 should not attempt to implement the complete product vision

Date: August 2026
Status: Accepted
Area: Product

Decision

V1 should focus on the core functionality defined in the V1 scope.

Advanced functionality should be deferred where implementing it would:

significantly increase complexity;

delay the core product;

introduce unnecessary dependencies;

create architectural fragility.


Rationale

A functional, reliable foundation is more valuable than a broad but fragile first release.


---

DEC-015 — Future functionality should be anticipated, not prematurely implemented

Date: August 2026
Status: Accepted
Area: Architecture / Product

Decision

V1 should be future-proofed where reasonably practical, but should not implement speculative functionality merely because it may be useful later.

Rationale

There is a balance between:

under-designing

and:

over-engineering.

The project should establish stable foundations without building large abstractions for hypothetical requirements.

Consequences

Future requirements should be considered when defining stable data structures and interfaces, but implementation should remain focused on V1 needs.


---

12. Offline-first decisions

DEC-016 — Core functionality should work offline

Date: August 2026
Status: Accepted
Area: Product / Architecture

Decision

The core Garden Planner & Manager functionality should be usable without an internet connection.

Rationale

Gardening frequently occurs outdoors and in locations where reliable connectivity cannot be assumed.

Offline operation also improves resilience and privacy.

Consequences

Core data should be stored locally.

Future online features must not unnecessarily make core functionality dependent on network availability.


---

13. Import/export decisions

DEC-017 — User data should be exportable

Date: August 2026
Status: Accepted
Area: Data / Product

Decision

The application should provide a reliable way to export user data.

Rationale

Export supports:

backup;

portability;

migration;

user confidence;

future interoperability.


Consequences

The export format should use stable canonical identifiers and preserve meaningful relationships.


---

DEC-018 — Import/export should support long-term data portability

Date: August 2026
Status: Accepted
Area: Data

Decision

Import/export should be designed as a durable data interchange mechanism rather than merely a convenience feature.

Rationale

The application is expected to evolve substantially.

A stable interchange mechanism provides an additional safeguard against vendor/application lock-in and future migration problems.

Consequences

Changes to the data model should consider their effect on import/export.

Round-trip testing should be used.


---

14. Testing decisions

DEC-019 — Testing is part of architecture

Date: August 2026
Status: Accepted
Area: Development / Architecture

Decision

Testing should be designed alongside functionality rather than added only at the end.

Rationale

The project's modularity and data-preservation goals require confidence that changes do not cause unrelated regressions.

Consequences

Modules should be designed in ways that make their important behaviour independently testable.


---

DEC-020 — Data loss is a release-blocking concern

Date: August 2026
Status: Accepted
Area: Testing / Data

Decision

Known defects that can cause unintended user-data loss, corruption or destructive migration should normally block release.

Rationale

The accumulated garden record is one of the application's most valuable assets.

A feature that works perfectly but destroys historical data is unacceptable.


---

15. Development decisions

DEC-021 — Prefer simple architecture over unnecessary sophistication

Date: August 2026
Status: Accepted
Area: Architecture / Development

Decision

The project should actively challenge proposed complexity.

Before introducing an abstraction, framework, service, dependency or architectural layer, ask:

Is it necessary?

What problem does it solve?

Could a simpler solution work?

Does it reduce or increase coupling?

Does it make testing easier or harder?

Will it help future modules?

Does it create maintenance burden?


Rationale

Future-proofing does not mean building the most elaborate architecture possible.

The goal is a robust architecture with enough structure to grow safely.


---

DEC-022 — Avoid premature abstraction

Date: August 2026
Status: Accepted
Area: Development

Decision

The project should not create elaborate generic abstractions solely because something might eventually need them.

Abstraction should normally be introduced when:

a real recurring need exists;

a stable boundary is identifiable;

the abstraction reduces coupling or duplication;

its benefits outweigh its complexity.


Rationale

Premature abstractions can become constraints rather than safeguards.


---

DEC-023 — Explainable development instructions are required

Date: August 2026
Status: Accepted
Area: Development

Decision

Development guidance should explain not only what to do but, where useful, what the action accomplishes and why it is being done.

Rationale

The project is being developed in a workflow where the user may execute development instructions without extensive programming experience.

Clear explanations reduce the risk of blindly making changes that have unintended consequences.

Consequences

Implementation instructions should be explicit and ordered.


---

16. Documentation decisions

DEC-024 — Documentation is part of the project

Date: August 2026
Status: Accepted
Area: Development

Decision

Important product and architectural knowledge should be maintained in project documentation rather than relying on conversation history.

Rationale

The project is large enough that conversation history alone is not a reliable long-term specification.

Documentation also makes it possible to continue development in a new chat without reconstructing decisions from memory.

Consequences

Significant decisions should be recorded in the appropriate .md document.


---

DEC-025 — Each document should have a defined responsibility

Date: August 2026
Status: Accepted
Area: Documentation

Decision

Project documents should each have a clear purpose.

The project should avoid creating large documents that simply duplicate other specifications.

Rationale

Duplicated documentation eventually becomes contradictory.

A smaller set of authoritative documents is easier to maintain.


---

DEC-026 — Project documentation must be sufficient to restart development

Date: August 2026
Status: Accepted
Area: Documentation

Decision

The documentation set should eventually contain enough information for a new development chat to understand:

what the product is;

what V1 includes;

what it deliberately excludes;

the data model;

architecture;

module boundaries;

UX;

technical implementation;

testing;

migration;

important decisions;

future direction.


Rationale

Development may need to move between conversations.

The project should not depend on a single conversation retaining all context.


---

17. Documentation maintenance rules

DEC-027 — Decisions should be updated when superseded

Date: August 2026
Status: Accepted
Area: Documentation

Decision

When an accepted decision changes, the old decision should not simply be deleted.

Instead:

1. mark the old decision Superseded;


2. identify the new decision;


3. record the reason for the change;


4. update affected specifications.



Rationale

Preserving decision history helps explain how the architecture evolved.


---

DEC-028 — Specifications are authoritative over conversation history

Date: August 2026
Status: Accepted
Area: Documentation

Decision

Once a decision or specification has been formally recorded in project documentation, that documentation should be treated as the authoritative project reference unless explicitly revised.

Rationale

Conversation discussion is exploratory.

The project documentation represents the current agreed state.


---

18. Decisions about future development

DEC-029 — New modules should be independently developable where practical

Date: August 2026
Status: Accepted
Area: Architecture / Development

Decision

Future modules should be documented sufficiently that they can be developed semi-independently and subsequently integrated into the overall application.

Rationale

This supports:

parallel development;

staged development;

reduced core-product disruption;

easier testing;

easier future continuation in separate development chats.


Consequences

Each substantial future module should eventually have:

a defined purpose;

scope;

entities/interfaces;

dependencies;

UX requirements;

data requirements;

testing requirements;

integration requirements.



---

DEC-030 — Core functionality should not depend unnecessarily on optional modules

Date: August 2026
Status: Accepted
Area: Architecture

Decision

Optional modules should not become mandatory dependencies of the core product unless explicitly approved.

Rationale

The core product must remain reliable even while future modules are unfinished, disabled or unavailable.

Consequences

The architecture should favour optional integration points where appropriate.


---

19. Deliberately deferred decisions

The following areas are recognised but should not be prematurely fixed unless required for V1.

DEC-031 — Advanced recommendation/AI approach

Date: August 2026
Status: Deferred
Area: Product / Architecture

Decision

The exact long-term approach to advanced recommendation intelligence is deferred.

Potential future approaches may include:

increasingly sophisticated rule systems;

statistical approaches;

machine-learning approaches;

AI-assisted reasoning;

combinations of these.


Rationale

V1 should establish trustworthy structured data and explainable rules before committing to sophisticated intelligence.


---

DEC-032 — Cloud synchronisation

Date: August 2026
Status: Deferred
Area: Architecture / Product

Decision

Cloud synchronisation is not required for the V1 core product.

Rationale

Offline-first operation is a priority.

Cloud functionality can be evaluated later without making it a prerequisite for core gardening functionality.


---

DEC-033 — Social/community functionality

Date: August 2026
Status: Deferred
Area: Product

Decision

Social/community features are not part of the V1 core.

Rationale

They would introduce substantial additional complexity, moderation requirements, privacy considerations and infrastructure.


---

DEC-034 — Commercial ecosystem/integrations

Date: August 2026
Status: Deferred
Area: Product

Decision

Retailer, supplier, product marketplace and other commercial integrations are deferred.

Rationale

They are not required to establish the core Garden Planner & Manager product.


---

20. Rejected approaches

DEC-035 — Build the complete product before validating the core

Date: August 2026
Status: Rejected
Area: Product

Decision

The project will not attempt to build the entire long-term feature set before establishing a reliable V1 core.

Rationale

This would increase development time, coupling and risk while delaying validation of the fundamental product.


---

DEC-036 — Treat all functionality as one tightly coupled application layer

Date: August 2026
Status: Rejected
Area: Architecture

Decision

The application will not be designed as a tightly coupled collection of screens where each new feature requires widespread modification.

Rationale

This directly conflicts with the project's modularity and maintainability objectives.


---

DEC-037 — Use translated strings as underlying data identifiers

Date: August 2026
Status: Rejected
Area: Data / Localisation

Decision

Translated user-facing text will not be used as canonical database identifiers.

Rationale

It would make localisation, migration, imports, exports and interoperability unnecessarily fragile.


---

21. Decision review process

A significant proposed change should be evaluated against existing decisions.

Before changing an established architectural or product decision, ask:

1. What problem are we solving?


2. Why is the existing decision insufficient?


3. What new complexity does the change introduce?


4. What existing functionality could be affected?


5. What happens to existing user data?


6. What modules are affected?


7. What tests must change?


8. What documentation must change?


9. Is this genuinely required now?


10. Could the change be deferred?



If the answer indicates that an existing decision should change, update this document rather than silently diverging from it.


---

22. Current architectural principles derived from the decision log

The accumulated decisions can be summarised into the following principles.

1. Protect the core

The core gardening workflow must remain reliable.

2. Protect the data

User history should survive application evolution.

3. Separate planning from reality

A plan is not an event.

4. Separate knowledge from experience

General gardening knowledge is not the same thing as what happened in one user's garden.

5. Keep uncertainty explicit

Unknown is not the same as false.

6. Keep the canonical data language stable

English identifiers underpin the data model.

7. Localise the experience, not the data

Users can interact with the application in different languages without changing the underlying data.

8. Keep modules reasonably independent

A feature should not unnecessarily require changes throughout the application.

9. Minimise blast radius

Small changes should remain small changes.

10. Prefer simple solutions

Future-proofing should not become over-engineering.

11. Test what matters

Data integrity and core workflows receive the highest testing priority.

12. Document important reasoning

The project should not depend on conversation memory.

13. Build for evolution

V1 should provide a foundation for V2+ without prematurely implementing every future idea.


---

23. Decision log maintenance

This document should be updated when:

a significant architectural decision is made;

a major product scope decision is made;

an important data-model decision is made;

an existing decision is changed;

an important approach is deliberately rejected;

a previously deferred question is resolved.


Do not record every implementation detail.

The purpose of this document is to preserve important decisions and their reasoning.

The project specifications remain responsible for the detailed implementation requirements.

---

DEC-038 — Native Android (Kotlin + Jetpack Compose) is the V1 technology stack

Date: September 2026
Status: Accepted
Area: Architecture / Development

Decision

V1 is developed as a native Android application using:

- Kotlin
- Jetpack Compose
- Android Jetpack (Navigation, lifecycle, viewmodel)
- Room over SQLite
- Kotlin Coroutines
- Kotlin Flow
- Hilt for dependency injection
- Android Studio / Gradle

Flutter / Dart is not the V1 stack. Cross-platform support is not a V1
requirement.

Rationale

PHASE_0_PROJECT_FOUNDATION.md, V1_IMPLEMENTATION_PLAN.md and
IMPLEMENTATION_PLAN.md all specify the native Android stack.
V1_TECHNICAL_ARCHITECTURE.md had retained older Flutter/Dart content
that conflicted with those documents. ARCHITECTURE_PLAN.md already
adjudicated the conflict in favour of native Android. This decision
records that adjudication formally and removes the conflict from the
specification set.

Consequences

- V1_TECHNICAL_ARCHITECTURE.md is rewritten to reflect the native
  Android stack. All framework-agnostic content (layering, module
  ownership, domain semantics, recommendation architecture, data
  authority, migration, import/export pipeline) is unchanged. Only the
  technology-specific passages change.
- The domain layer remains Android-independent in principle so that
  domain logic is testable without the Android runtime and could in
  principle be ported later. V1 does not attempt cross-platform.
- A future iOS application, if ever pursued, would be a separate
  client against the same domain semantics. It is not part of V1.

Related documents

docs/V1_TECHNICAL_ARCHITECTURE.md
docs/PHASE_0_PROJECT_FOUNDATION.md
docs/ARCHITECTURE_PLAN.md
docs/V1_IMPLEMENTATION_PLAN.md
docs/IMPLEMENTATION_PLAN.md

Supersedes

Any earlier implicit assumption that V1 was Flutter-based.

---

DEC-039 — Map and spatial rendering technology

Date: September 2026
Status: Accepted
Area: Architecture / Presentation

Decision

V1 uses MapLibre GL Native (Android) as the map rendering engine,
accessed through a thin Compose wrapper. The map library is treated
as an implementation detail of the spatial presentation layer, not as
part of the domain.

The domain stores geometry and dimensions in a technology-independent
form (see V1_DATABASE_SCHEMA.md §13–15). The map component consumes
and produces that form. Replacing the map library must not require
changes to garden records or spatial history.

If the Phase 0 proof of concept reveals that MapLibre cannot support
the required editing interactions within the V1 timeline, the fallback
is a Compose Canvas renderer for V1, with the same domain contract.
This is the only pre-approved fallback and does not require a new
decision.

Rationale

- The required map is a garden-planning view, not a street or routing
  map. It shows polygons, lines, points, dimensions and overlays.
- Offline-first operation is a core product constraint. MapLibre
  supports offline tile caching without a paid tier or account.
- No mandatory external account or Google Play Services dependency
  aligns with the offline-first and privacy-first principles.
- Vector tiles allow the earthy, low-contrast palette required by
  V1_VISUAL_DESIGN_SPECIFICATION §28–29 to be applied to the base
  map, not just overlays.
- No per-user licensing cost or vendor terms that constrain offline
  behaviour.

Rejected alternatives

- Google Maps SDK — Play Services dependency, offline tile
  restrictions in the standard terms, styling limits, and a
  mandatory Google account for some configurations. Poor fit for
  offline-first.
- Mapbox — strong product but per-user pricing and vendor terms that
  make offline caching awkward at scale.
- osmdroid — raster-only, dated visual language, awkward offline.
- Pure Compose Canvas — viable but reimplements tile loading,
  gesture handling, hit-testing and layer composition. Accepted as
  fallback only.

Consequences

- Phase 0 §22 proof of concept demonstrates: displaying tiles,
  displaying a polygon garden boundary, displaying a growing-space
  polygon, selecting a spatial object, and basic geometry editing.
- The map wrapper lives in ui/garden/ and depends on domain spatial
  types, never the reverse.
- MapLibre styles are defined as project assets, not inline in code.
- The spatial data model is defined independently and does not
  reference MapLibre types.

Related documents

docs/V1_TECHNICAL_ARCHITECTURE.md §23–24
docs/GARDEN_VOCABULARIES.md
docs/V1_DATABASE_SCHEMA.md §13–15
docs/PHASE_0_PROJECT_FOUNDATION.md §22

---

DEC-040 — Vocabulary implementation pattern

Date: September 2026
Status: Accepted
Area: Data / Architecture

Decision

Controlled vocabularies are implemented according to the four
categories defined in VOCABULARY_INDEX.md §3, using the following
patterns uniformly across the codebase.

1. Fixed enum (hemisphere, activity status, recommendation status,
   confidence, information state, evidence type, and the other
   genuinely bounded vocabularies)

   Kotlin `enum class` with an explicit canonical identifier:

       enum class Hemisphere(val id: String) {
           NORTHERN("northern"),
           SOUTHERN("southern"),
           EQUATORIAL("equatorial"),
           GLOBAL("global"),
           UNKNOWN("unknown")
       }

   The `id` is the value stored in Room, used in rules, and written
   to import/export. The enum constant name is a code-level
   convenience and MUST NOT be used as a stored value.

   Room stores these as TEXT columns. Room TypeConverters map
   enum <-> id. Reading an unknown id from the database is a
   validation error, not a silent fallback.

2. Reference data (plants, cultivars, sources, specific problems,
   specific pests/diseases when they carry their own attributes)

   Room entities. Reference data is authored, versioned, and shipped
   as seed content, or imported as knowledge packages.

3. User-extensible reference data (custom rotation groups, custom
   organisational tags)

   Room entities with an `owner` or `is_system` column. User-created
   values are never promoted to system knowledge automatically.

4. Structured value (pH, temperature, quantity, dimension, date
   range, coordinate)

   Kotlin value classes wrapping the underlying primitive with unit
   and validation. Not stored as vocabulary strings.

Display labels are never stored. Display strings are resolved through
the localisation layer from the canonical id.

Rationale

- Storing enum ordinals is unsafe: inserting a new value renumbers
  existing records. Canonical ids are stable.
- A uniform pattern across all fixed vocabularies prevents the
  common drift where some vocabularies become enums, others become
  sealed classes, and others become string constants.
- Making the id explicit makes localisation a pure mapping concern
  and keeps rules and queries independent of display language.
- Reference data as Room entities (not enums) is required because
  reference data grows without a code release.

Consequences

- A single `VocabularyId` pattern is established in core/. All
  fixed vocabularies follow it.
- Phase 0 implements at least one fixed enum (Hemisphere) and one
  Room-backed reference entity (Plant) to demonstrate both patterns
  in the vertical slice.
- Validation functions exist to verify that a string is a valid id
  in a given vocabulary, used by import and by domain validation.
- No translated string may be written to a database column or used
  as a rule input.

Related documents

docs/VOCABULARY_INDEX.md §3, §14–17
docs/vocabularies/CORE_VOCABULARIES.md
docs/vocabularies/*.md
docs/PHASE_0_PROJECT_FOUNDATION.md §12
docs/V1_TECHNICAL_ARCHITECTURE.md §18

---

DEC-041 — Historical change mechanism for state entities

Date: September 2026
Status: Accepted
Area: Data

Decision

The application distinguishes two kinds of persistent record.

Event records
  Activities, observations, measurements, harvests, harvest losses,
  user decisions, recommendation records.

  These are inherently historical. They are created once and are not
  "updated" in the ordinary sense. Ordinary corrections are handled
  by explicit correction records or by a documented modification
  reason and audit trail. They require no separate history mechanism.

State records
  Growing space geometry and dimensions, plant instance location,
  and — as later requirements arise — other mutable garden state.

  For state records, historical change is captured using companion
  history tables written in the same transaction as the current-state
  update.

  Pattern:

      GrowingSpace           (current state)
      GrowingSpaceHistory    (append-only, references GrowingSpace)

  Each history row records the prior value, the effective period
  (valid_from, valid_to), the recorded_at timestamp, and the reason
  for the change where relevant.

  Current state is read from the primary table. Historical state is
  queried from the history table using effective-period predicates.

  History rows are append-only. They are never updated in place.

Rationale

- Most entities in the schema are event records and need no history
  mechanism. Applying a bitemporal model to the entire schema would
  add complexity to every query for no benefit.
- State entities that need history need it because the question
  "what did this space look like when the 2025 crop was planted?"
  is a real V1 product question (V1_DATABASE_SCHEMA §15).
- Companion history tables are simpler to implement and to query in
  Room than fully bitemporal rows, and do not complicate uniqueness
  constraints on the primary table.
- Append-only history rows make migration and audit straightforward.

Rejected alternatives

- Full bitemporal columns on every mutable entity. Adds complexity
  to every query and every constraint for a benefit only a few
  entities require.
- Event-sourced state. Correct but disproportionate for V1.
- Effective-dated rows in the primary table (current is the row
  with valid_to IS NULL). More elegant but harder to constrain and
  to map cleanly through Room.

Consequences

- Phase 0 delivers the pattern for GrowingSpace as the vertical
  slice's history-safe edit demonstration.
- Subsequent state entities adopt the pattern only when a real
  requirement exists. No speculative history tables.
- The pattern is documented in V1_DATABASE_SCHEMA.md §15 so that
  Phase 1 schema work follows it.

Related documents

docs/V1_DATABASE_SCHEMA.md §15
docs/DATA_MODEL.md §11, §63
docs/DATA_MIGRATION_STRATEGY.md
docs/CORE_ARCHITECTURE.md §20
docs/IMPLEMENTATION_PLAN.md §13

---

DEC-042 — User preference storage split

Date: September 2026
Status: Accepted
Area: Data / Architecture

Decision

User preferences are split by whether they participate in garden data
queries or reasoning.

Garden-affecting preferences → Room

  Favourite plants, plants to avoid, water-conservation priority,
  pollinator priority, low-maintenance preference, food-production
  priority, native-plant preference, experimentation preference.

  These participate in recommendation candidate generation,
  filtering, and rule evaluation. They are garden data and live in
  Room alongside other garden records. They are exported with the
  garden. They are versioned by the same migration discipline.

Display / device preferences → Jetpack DataStore

  Theme (light/dark/system), unit system (metric/imperial), UI
  language, notification category settings, quiet periods,
  last-viewed screen, temporary filter state.

  These are per-device, do not participate in reasoning, and do not
  belong in an export. They are not migrated by the garden schema
  migration mechanism.

Stored measurements remain in canonical units regardless of the
user's unit preference. Conversion to display units happens at the
presentation layer only. Changing the unit preference must never
alter a stored measurement.

Rationale

- Recommendation rules need to query and join against garden-
  affecting preferences. DataStore is not queryable for this purpose.
- Display preferences must survive as local state across garden
  imports and exports without polluting the interchange format.
- Splitting the two prevents the common failure where a unit
  preference change silently rewrites historical measurements.

Consequences

- Phase 0 establishes both patterns: a Room-backed Preference entity
  and a DataStore-backed PreferencesRepository.
- The export format includes garden-affecting preferences and
  excludes display preferences.
- Presentation of any measurement performs a canonical → display
  conversion using the current unit preference; the stored value is
  never rewritten.

Related documents

docs/V1_SCOPE.md §7
docs/MODULE_ARCHITECTURE.md §18
docs/V1_USER_EXPERIENCE.md §25
docs/IMPORT_EXPORT_SPECIFICATION.md §4
docs/V1_TECHNICAL_ARCHITECTURE.md §21

---

DEC-043 — Phase 0 (project foundation) is complete

Date: September 2026
Status: Accepted
Area: Architecture / Development / Data

Decision

Phase 0 of the Garden Planner & Manager project is complete.

All 26 deliverables listed in
PHASE_0_PROJECT_FOUNDATION.md §30 are met. All acceptance criteria in
§31 pass. The vertical slice required by §36 — Create Garden → Create
Growing Space → Persist → Reload → Verify history-safe edit — passes
as an automated instrumented test.

Phase 1 (data and persistence foundation) may begin.

Rationale

PHASE_0_PROJECT_FOUNDATION.md §36 states that Phase 0 ends when both
the §30 deliverable list is met and the §31 acceptance criteria pass.
Both conditions are satisfied.

The evidence for each §30 and §31 item is recorded in the Phase 0
closure walkthrough conducted in development discussion in September
2026. Every item was verified against a running build, a passing test,
      or a committed artefact. No item was declared met on the strength of
      intent or design alone.

The foundation supports Phase 1 without requiring restructuring. The
layered package boundaries, the schema versioning mechanism, the
migration test harness, the vocabulary enforcement, the repository and
use-case patterns, the dependency injection setup, and the offline
verification method are all in place and will be used as-is by Phase 1
work.

Consequences

- Phase 1 work begins.

- The following versions are pinned and were current at closure:
  AGP 8.7.3, Kotlin 2.1.0, Compose BOM 2025.01.00, Room 2.6.1,
  Hilt 2.54, DataStore 1.1.7, MapLibre 11.8.7, Spotless 8.9.0,
  ktlint 1.5.0, detekt 1.23.8, JUnit 5.11.3, JUnit 4.13.2,
  MockK 1.13.13, Turbine 1.2.0, Robolectric 4.14.1.

- Application version is 0.1.0. Database schema version is 4.
  Schema versions 1 through 4 are committed in app/schemas/.

- Three gaps are recorded explicitly rather than hidden:

  1. Export does not exist. The §31 criteria requiring garden-affecting
     preferences to survive export and display preferences to be
     excluded from export are met conditionally: the repository
     structures that make this possible are in place, but no export
     code exists. This is Phase 7 work per IMPLEMENTATION_PLAN.md §9.

  2. MapLibre drag-vertex-to-move is not implemented. The other five
     interactions §22 requires are demonstrated. The gap is
     documented in MapLibrePoc.kt and is acceptable because the proof
     of concept is scheduled for deletion when the real Garden screen
     lands.

  3. Robolectric is used by one test (RoomOnJvmTest). The library is
     on the classpath and exercised, satisfying §30 item 21, but it
     is not a widely-used part of the test strategy.

- Phase 0 artefacts are debug-gated and scheduled for removal:
  MapLibrePoc, DiagnosticsFooter, and the INTERNET permission in
  app/src/debug/AndroidManifest.xml. Each disappears when its
  replacement lands.

- No V1 gardening workflow is end-to-end functional in the UI. Phase 0
  is a foundation. The five primary screens show empty states; the
  Garden tab shows the MapLibre proof of concept in debug builds. This
  is the intended state at Phase 0 closure.

- The specification set remains authoritative. Phase 1 work is bound
  by the same rules that governed Phase 0: ask for the relevant
  specification sections before writing code, never invent vocabulary
  identifiers, flag every specification ambiguity rather than resolving
  it silently.

Related documents

docs/PHASE_0_PROJECT_FOUNDATION.md
docs/IMPLEMENTATION_PLAN.md
docs/ARCHITECTURE_PLAN.md
docs/CORE_ARCHITECTURE.md
docs/V1_TECHNICAL_ARCHITECTURE.md
docs/MODULE_ARCHITECTURE.md
docs/V1_DATABASE_SCHEMA.md
docs/DATA_MODEL.md
docs/DATA_MIGRATION_STRATEGY.md
docs/TESTING_STRATEGY.md
docs/DEVELOPMENT_WORKFLOW.md
docs/OFFLINE_VERIFICATION.md
docs/DECISION_LOG.md (DEC-038 through DEC-042)
docs/vocabularies/*.md

Supersedes

No earlier decision. This is the first decision to record Phase 0
completion.

---

DEC-044 — PlantInstance carries its own geometry

Date: September 2026
Status: Accepted
Area: Data

Decision

PlantInstance gains an optional geometry field, using the same
representation as GrowingSpace: a point, line or polygon in the
garden's local spatial frame, stored as paired geometry_type and
geometry_data columns.

V1_DATABASE_SCHEMA §19 is updated to list geometry among the
optional fields.

Rationale

The schema as originally drafted (§19, v0.3) modelled PlantInstance
location through two relationships: growing_space_id and
spatial_object_id. During Phase 1 step 1b a case surfaced that
neither can express: a tree.

B3 recorded the clarification that a tree is logically a plant, not
a spatial object. That resolves the vocabulary question but leaves
the location question open. A tree cannot be "inside a GrowingSpace"
in any meaningful sense, and attaching it to a SpatialObject such as
a path or a water source does not describe the tree's own location.
The only faithful representation is to give the PlantInstance its
own geometry.

Extending geometry to PlantInstance rather than creating a
separate tree-specific entity follows DEC-021 (prefer simple
architecture) and §74 (deliberate V1 simplifications). The same
mechanism applies naturally to other location shapes:
specimen shrubs, hedge lines drawn as a line, and a bed-wide
sowing batch drawn as a polygon.

Consequences

- PlantInstance.geometry is optional. A plant inside a bed may
  carry no individual geometry; the growing_space_id relationship
  is sufficient.
- PlantInstance may now carry a location via any of three paths:
  growing_space_id, spatial_object_id, or its own geometry.
  These are not mutually exclusive and are not required to be
  consistent by schema. Consistency, if needed, is a domain
  concern.
- PlantInstance geometry changes are not tracked in a history
  table in step 2a. DEC-041 names PlantInstance location among
  the state records that need history; that is step 2b's scope.
  The geometry column added here is the field that step 2b will
  write history for.
- The geometry serialisation reuses GeometryGeoJson and the paired
  geometry_type/geometry_data pattern already established for
  GrowingSpace and SpatialObject. No new geometry code.

Related documents

docs/V1_DATABASE_SCHEMA.md §19
docs/DATA_MODEL.md §15, §17
docs/DECISION_LOG.md DEC-041, DEC-021
docs/vocabularies/GARDEN_VOCABULARIES.md §7

Supersedes

No earlier decision. This extends PlantInstance's representation
within the existing spatial model.

---

DEC-045 — Observation is linked to an Activity

Date: September 2026
Status: Accepted
Area: Data

Decision

Every Observation is linked to an Activity of type observation via
a required activity_id foreign key.

The Activity is the timeline entry: it records that the observation
was made, at what time and in what spatial context. The Observation
carries the content: what was observed, with what confidence.

Recording an observation creates both rows in a single transaction.

Rationale

V1_DATABASE_SCHEMA §30 defines Observation as a standalone entity
with its own required fields. ACTIVITY_VOCABULARIES §3.7 lists
observation as a valid activity type. The two documents were in
tension: if both existed without a link, they would describe one
event twice with no structural way to correlate them.

Three readings were considered:

(i)   Observation is an Activity. Rejected: §30 gives Observation
an entity shape with distinct required fields that do not
fit the Activity shape.
(ii)  Observation is a distinct entity, activity_type = observation
is the timeline entry, and the two records are linked.
(iii) activity_type = observation is a legacy value. Rejected:
ACTIVITY_VOCABULARIES §3.7 lists it as current.

Reading (ii) was chosen. It preserves both documents' intent, gives
the timeline a uniform record type, and makes the Observation
participate in the same activity-scoped queries the rest of the
schema uses.

Consequences

- observation.activity_id is required and references activity with
  RESTRICT.
- ObservationRepositoryImpl.insert creates both rows in a single
  transaction. The Activity's content is derived from the
  Observation: activity_type = observation, occurred_at =
  observed_at, location refs = the Observation's, status = active.
- Observation has no status column. Archiving the Observation
  archives the linked Activity; the DAO's default queries join the
  activity table to filter archived rows.
- The same pattern extends naturally to Measurement and Harvest,
  both of which have their own entity shape and are also legitimate
  things that happened. Each will be considered on its own merits;
  this decision does not automatically bind them.

Related documents

docs/V1_DATABASE_SCHEMA.md §30
docs/vocabularies/ACTIVITY_VOCABULARIES.md §3.7, §33
docs/DECISION_LOG.md DEC-007, DEC-008

Supersedes

No earlier decision. This resolves a latent ambiguity between §30
and ACTIVITY_VOCABULARIES §3.7.

---

DEC-046 — Unified QuantityUnit vocabulary for activity, measurement and plant numeric facts

Date: October 2026
Status: Accepted
Area: Data

Decision

Two previously separate unit vocabularies — ActivityQuantityUnit
(introduced with Activity in step 3a) and MeasurementUnit
(introduced with Measurement in step 3c) — are unified into a
single QuantityUnit vocabulary.

The unified vocabulary contains every value from both prior
vocabularies, plus three new values needed by Plant §41 numeric
facts: centimetre, day, week. Twenty-eight values in total.

The hour/hours and minute/minutes collisions (Activity used
singular; Measurement used plural) are resolved in favour of the
singular form. A manual database migration
(Migrations.MIGRATION_19_20) rewrites any existing measurement.unit
value of 'hours' or 'minutes' to 'hour' or 'minute' respectively.

Rationale

The two vocabularies were created in separate steps before their
overlap was noticed. They share a substantial value set (litre,
millilitre, gram, kilogram, metre, etc.) with no semantic
difference. VOCABULARY_INDEX §13.1 explicitly discourages
duplicate concepts across vocabularies.

Step 4c (Plant §41 numeric facts) needs a unit vocabulary covering
the union of both prior sets plus three new units. Creating a third
vocabulary would have tripled the duplication. Unifying now is
cheaper than unifying later, and cost-free in data terms: no
production data exists.

Consequences

- ActivityQuantityUnit and MeasurementUnit enums are deleted.
  Every Kotlin reference to them becomes a reference to
  QuantityUnit.

- No SQL schema change. The Activity.unit and Measurement.unit
  columns are still TEXT; only the set of permitted id values
  grows, and two existing ids are renamed.

- MIGRATION_19_20 is the project's first non-auto migration. The
  pattern (a data-only migration registered via Room's
  addMigrations) is recorded here as the precedent for future
  data rewrites.

- The unit vocabulary is now stable for future plant facts
  (step 4c-B), soil records, harvests and any other numeric fact
  entity. New units are added by extending QuantityUnit.

Rejected alternatives

- Extend MeasurementUnit and use it for plant facts (option A of
  step 4c). Rejected because Activity would remain on a separate
  vocabulary, and the naming would become a misnomer.

- Create a new PlantValueUnit just for plant facts (option B of
  step 4c). Rejected because it duplicates values from two
  existing vocabularies.

Related documents

docs/V1_DATABASE_SCHEMA.md
docs/DECISION_LOG.md DEC-040
docs/vocabularies/ACTIVITY_VOCABULARIES.md §20

---

DEC-047 — Plant §41 field set is stored across seven categories

Date: October 2026
Status: Accepted
Area: Data

Decision

The field set that PLANT_VOCABULARIES §41 presents as a flat list of
approximately 80 fields is stored across seven categories, each
chosen for the shape of the fields it contains:

§41.1  Scalar classifications on `plant` (14 fields)
§41.2  Multi-value classifications in `plant_multi_value`
(11 kinds)
§41.3  Numeric facts in `plant_numeric_fact` (15 kinds)
§41.4  Temporal facts in `plant_temporal_fact` (6 kinds)
§41.5  Free-text notes in `plant_note` (14 kinds)
§41.6  Relationships in `plant_relationship`,
`plant_problem_relationship`, `plant_source` (9 fields)
§41.7  Reference data (`rotation_group` entity)

PLANT_VOCABULARIES §41 is rewritten to reflect this structure. The
flat field list it previously presented is removed.

Rationale

Three documents were in tension.

PLANT_VOCABULARIES §41 lists ~80 fields for the Plant record and
reads, on first encounter, as a request for an 80-column table.

PLANT_VOCABULARIES §29 states that most of those fields are "plant
knowledge, reference data, measurements, ranges or relationships
rather than vocabulary values."

V1_DATABASE_SCHEMA §21 states that "a lightweight generic knowledge
structure may be used where appropriate rather than creating a
separate table for every type of horticultural fact," and adds that
"the implementation may split frequently queried knowledge types
into specialised tables where this materially improves validation
or performance."

Reading §41 literally yields an unwieldy single table. Reading §21
alone yields an entity-attribute-value table with no compile-time
type safety, awkward range support, and expensive full-plant loads.
Neither reading serves the codebase.

The seven-category structure preserves the intent of §21 — no
separate table per fact type, extensible without schema churn for
the numeric, temporal and note categories — while keeping the type
safety and validation the rest of the codebase relies on for the
scalar and multi-value fields.

Rejected alternatives

Pure flat columns.

Put every §41 field on the `plant` table. Rejected because it
produces an ~80-column entity; makes ranges and ranges-with-
typical-values impossible without two or three columns per
numeric field; forces null-everywhere rows for plants that do
not populate the many optional fields; and makes the entity
unusable for any purpose that needs only a small subset of the
data.

Pure generic knowledge structure.

A single table with `subject_type`, `subject_id`,
`knowledge_type`, `value`, `unit` and the other fields listed in
§21. Rejected because it loses compile-time type safety; makes
range semantics (min/max/typical) awkward to express; makes
partial loads expensive; and reduces the ability to validate a
value against its expected type in the mapper.

Consequences

- PLANT_VOCABULARIES §41 is rewritten around the seven categories.
  The rewritten section documents each category, lists its fields,
  names the table where applicable, and explains why each field
  belongs where it does.

- V1_DATABASE_SCHEMA §16 gains a one-sentence reference to
  PLANT_VOCABULARIES §41 for the full plant field set. The schema
  document continues to own the table definitions themselves.

- Adding a new §41 field follows the "pick the category that fits"
  rule recorded in the rewritten §41. A field that does not fit any
  category triggers a decision review rather than being forced into
  an unsuitable one.

- Five §41 fields remain deferred because their vocabularies have
  not been authored: `fertility_requirement`, `toxicity`,
  `toxic_parts`, `preservation_methods`, `support_type`. The
  rewritten §41 records them explicitly so the gap is visible.

- The category structure is extensible. If a future requirement
  introduces a field whose shape does not fit any of the seven
  categories — for example, a per-region set of rows rather than a
  single row with optional context — that is a signal to review the
  category list, not to force the field into an ill-fitting one.

Related documents

docs/vocabularies/PLANT_VOCABULARIES.md §41
docs/V1_DATABASE_SCHEMA.md §16, §21
docs/DECISION_LOG.md DEC-046
docs/DECISION_LOG.md DEC-040

Supersedes

No earlier decision. This is the first formal record of the §41
storage structure. The implementation that this decision documents
was produced incrementally across Phase 1 steps 4a–4e.

---

DEC-048 — Plant §41 is fully implemented

Date: October 2026
Status: Accepted
Area: Data

Decision

The five §41 fields previously deferred are now implemented. Their
vocabularies are:

FertilityRequirement (6 values, §41.1 scalar)
Toxicity (5 values, §41.1 scalar)
ToxicPart (10 values, §41.2 multi-value)
PreservationMethod (8 values, §41.2 multi-value)
SupportType (9 values, §41.2 multi-value)

PLANT_VOCABULARIES §41.8 is updated to note that no fields remain
deferred.

Rationale

Each of these fields was deferred because no vocabulary document
enumerated its values. The value sets above are derived from the
patterns established by neighbouring vocabularies:

- FertilityRequirement follows the scale of DroughtTolerance (§14)
  and WaterloggingTolerance (§15): very_low through very_high.
- Toxicity follows the sensitive/tolerant pattern of FrostSensitivity
  (§12) adapted for a safety context: non_toxic through highly_toxic.
- ToxicPart, PreservationMethod and SupportType are multi-value
  enumerations derived from the §41 field descriptions and, for
  SupportType, the illustrative examples in §23.

No individual value is a new concept the application did not already
reference. They fill enumerations whose field names existed in §41
without value definitions.

Consequences

- Two new scalar columns on plant, both nullable.
- Three new PlantMultiValueKind values; three new variants in
  PlantMultiValue; three new mapper arms.
- PLANT_VOCABULARIES §41 is now complete. Any future addition to
  that list will go through the same "choose the category that fits"
  rule recorded in DEC-047.

Related documents

docs/vocabularies/PLANT_VOCABULARIES.md §41
docs/DECISION_LOG.md DEC-047

Supersedes

No earlier decision. This closes the deferrals recorded in the
pre-code statements for Phase 1 steps 4 and 4c.

---

DEC-049 — intervention_type and target-type enum decisions

Date: October 2026
Status: Accepted
Area: Data

Decision

Two open questions are resolved without schema change.

1. `intervention_type` on Activity remains deferred.

ACTIVITY_VOCABULARIES §3.8 defers intervention categories to "the
Problem/Intervention domain where required". No such vocabulary
exists. PROBLEM_VOCABULARIES provides ProblemCategory,
ProblemSeverity, ProblemStatus and ProblemPriority, none of which
is an intervention category. Without a vocabulary, adding
`intervention_type` would mean either a free-text column (which
breaches DEC-040) or an invented vocabulary (which breaches the
"no invented identifiers" rule).

The field is deferred until ACTIVITY_VOCABULARIES §3.8 is
expanded with an intervention-category section. This is a
documentation task, not a schema task.

2. PlanTargetType, RecommendationSubjectType and
   InboxItemRelatedEntityType remain separate enums.

PlanTargetType and RecommendationSubjectType currently share
identical value sets. InboxItemRelatedEntityType differs
(observation, experiment in place of cultivar, area, spatial
object). The step 6 R2 decision recorded the reason for keeping
PlanTargetType and RecommendationSubjectType separate:
independent evolution. That reasoning is now formally extended to
cover all three.

A future unification into a shared GardenEntityType remains
possible if a real requirement surfaces. Until then, the three
remain separate.

Rationale

Both items are decisions not to act. Recording them explicitly
prevents future work from drifting into either silently. The
alternative — leaving them as inline comments in past commits —
would lose the reasoning the next time someone revisits the
question.

Consequences

- `intervention_type` is a known gap in Activity. Users cannot
  categorise an intervention beyond its being an activity of type
  `intervention`. This matches Phase 1's scope.

- No change to the three target-type enums.

Related documents

docs/vocabularies/ACTIVITY_VOCABULARIES.md §3.8
docs/DECISION_LOG.md DEC-040, DEC-047
docs/DECISION_LOG.md DEC-036 in step 6 (RecommendationSubjectType)

Supersedes

No earlier decision. This records resolution of items flagged in
earlier Phase 1 steps.

---

**DEC-050 — Garden map basemap is provisional online demo tiles**
Date: November 2026
Status: Superseded by DEC-052
Area: Architecture / Product

**Decision**
Step 9f renders the Garden map over MapLibre's public demo basemap
(https://demotiles.maplibre.org/style.json), the same source the Phase 0 proof of concept used.
INTERNET permission moves from the debug manifest to the main manifest. This is an explicit,
provisional deviation from DEC-016 (offline-first) for the Garden tab only; all other core screens
remain fully offline.

**Rationale**
The user chose to retain the POC's basemap rather than deliver a no-basemap "site plan" view in 9f.
The trade-off is accepted: the Garden tab requires connectivity until the basemap is migrated. 
MapLibreStyleConstants.STYLE_URL is a single constant; switching to no-basemap or a bundled style
is a one-line change plus a manifest revert.

**Consequences**
- The Garden tab does not render in airplane mode. Offline verification of other screens is
  unchanged.
- The demo tile server is not licensed for production. A real tile source (bundled, cached, or
  self-hosted) is owed before any user-facing release.
- The basemap can be removed at any time by setting STYLE_URL = null; the map then renders shapes
  on a neutral background with no INTERNET needed.

**Related documents**
docs/DECISION_LOG.md DEC-016
docs/OFFLINE_VERIFICATION.md (must be updated to note the Garden tab exception)
docs/V1_SCREEN_SPECIFICATION.md §7, §79

**Supersedes**
No earlier decision. This is the first formal record of the online basemap choice.

---

**DEC-051 — SpatialObject geometry history via companion table**
Date: November 2026
Status: Accepted
Area: Data / Architecture

**Decision**
SpatialObject gains a companion history table spatial_object_history (schema v28), following the DEC-041 pattern already used for GrowingSpace and PlantInstance. Geometry changes on a SpatialObject write the prior state to the history table in the same transaction as the current-state update. History is append-only. The user explicitly authorised this in the 9g pre-code statement.

**Rationale**
9g enables map editing of both growing spaces and spatial objects. Growing-space edits already write history via GrowingSpaceRepository.updateGeometry. Editing spatial-object geometry without equivalent history would create two ways to change a shape — one historical, one not — undermining DEC-041's consistency. Adding the companion table now, while the schema bump is small (one new table, no column changes), is cheaper than adding it after production data exists.

**Consequences**
- GARDEN_DATABASE_VERSION = 28.
- AutoMigration(from = 27, to = 28).
- SpatialObjectHistoryEntity, SpatialObjectHistoryDao, SpatialObjectHistoryRepository, SpatialObjectHistoryRepositoryImpl added, mirroring the growing-space equivalents minus dimension columns (SpatialObject has none).
- SpatialObjectDao.updateGeometry query added.
- SpatialObjectRepository.updateGeometry(id, newGeometry, effectiveAt, reason) added. Note the signature difference from growing spaces: newGeometry is non-null because SpatialObject.geometry is required (A5).
- UpdateSpatialObjectGeometry use case added.
- IdGenerator.newSpatialObjectHistoryId() added; UuidIdGenerator implements it.
- SpatialObjectRepositoryImpl gains db, spatialObjectHistoryDao, idGenerator constructor parameters. All construction sites must update.

**Related documents**
docs/DECISION_LOG.md DEC-041
docs/V1_DATABASE_SCHEMA.md §14, §15
docs/DATA_MODEL.md §9

**Supersedes**
No earlier decision. This extends DEC-041 to a third state entity.

---

**DEC-052 — Garden map is 100% offline using inline MapLibre style JSON**
Date: December 2026
Status: Accepted
Area: Architecture / Product

**Decision**
The Garden map renders exclusively against an inline offline MapLibre
style (`MapLibreStyleConstants.LOCAL_STYLE_JSON` in `GardenMapStyle.kt`)
with client-side GeoJSON vector layers and marker bitmaps. Neither the
main manifest nor any debug manifest declares `INTERNET`.

**Rationale**
Provisional `DEC-050` relied on `demotiles.maplibre.org`, causing blank
tiles offline and requiring `INTERNET` in `AndroidManifest.xml`. Using
an inline neutral canvas style satisfies `DEC-016` (strict offline-first)
across every screen and build variant without remote tile dependencies.

**Consequences**
- `app/src/main/AndroidManifest.xml` declares zero network permissions;
  `app/src/debug/AndroidManifest.xml` is removed.
- `GardenMapStyle.install` configures all grid, area, spatial-object,
  growing-space, and plant layers locally on top of the inline style.
- Re-introducing remote basemap tiles later would require an explicit
  decision record and updated offline fallback behaviour.

**Related documents**
docs/DECISION_LOG.md DEC-016, DEC-039, DEC-050
docs/OFFLINE_VERIFICATION.md

**Supersedes**
DEC-050.

---

**DEC-053 — Structured recurring cadence on Plan via plan.recurrence**
Date: December 2026
Status: Accepted
Area: Data / Planning

**Decision**
`Plan` gains a nullable `recurrence` column (schema v29, `@AutoMigration`
28 → 29) backed by the `PlanRecurrence` vocabulary (`weekly`,
`fortnightly`, `monthly`, `seasonal`).

**Rationale**
Recurring gardening routines (weekly watering, fortnightly feeding,
monthly checks, seasonal tasks) need deterministic cadence calculation
(`PlanRecurrence.nextDate`) rather than free-text notes. Making the
column nullable keeps existing one-off plans unaffected.

**Consequences**
- `GARDEN_DATABASE_VERSION = 29` (`AutoMigration(from = 28, to = 29)`).
- `PlanEntity` adds `recurrence: PlanRecurrence? = null`.
- Planner creation, editing, detail views, and completion/advance
  workflows handle optional recurrence offline.

**Related documents**
docs/V1_DATABASE_SCHEMA.md §40
docs/DEVELOPMENT_WORKFLOW.md §9

**Supersedes**
No earlier decision.

---

**DEC-054 — Plant/Cultivar provenance tracking, sparse cultivar overrides, and offline Plant Pack import/export**
Date: December 2026
Status: Accepted
Area: Data / Plant Knowledge / Import-Export

**Decision**
Schema v30 (`AutoMigration(from = 29, to = 30)`) adds optional provenance
columns (`data_origin`, `pack_id`, `pack_version` on `plant`;
`data_origin`, `pack_id` on `cultivar`) and the `cultivar_override`
companion table (`cultivar_id` FK `ON DELETE CASCADE`), paired with a
dedicated `PlantKnowledgeWriteRepository` and offline JSON Plant Pack
(`PlantPackCodec`) and CSV authoring/import/export workflows.

**Rationale**
Supporting user-authored species, cultivar refinements, and shareable
offline plant packs requires distinguishing built-in seed catalog entries
from user-created and imported records (`DataOrigin`) without duplicating
all parent plant attributes on every cultivar. Isolating mutations in
`PlantKnowledgeWriteRepository` keeps `PlantRepository` read-focused.

**Consequences**
- `GARDEN_DATABASE_VERSION = 30` (`AutoMigration(from = 29, to = 30)`).
- `CultivarOverrideEntity` stores sparse nullable overrides layered atop
  the parent `Plant` in UI and recommendation evaluation.
- Full garden backup import merges custom plants before domain records
  via `BackupCustomPlantImporter`.

**Related documents**
docs/V1_DATABASE_SCHEMA.md §16, §18
docs/IMPORT_EXPORT_SPECIFICATION.md
docs/KNOWLEDGE_BASE_STRATEGY.md

**Supersedes**
No earlier decision.

---

**DEC-055 — Activity InterventionType, detailed activity methods, and Harvest preservationMethod (schema v31)**
Date: December 2026
Status: Accepted
Area: Data / Activity & Harvest Logging

**Decision**
Schema v31 (`AutoMigration(from = 30, to = 31)`) adds:
- `activity.intervention_type` (nullable TEXT), backed by the new `InterventionType` vocabulary (`pest_control`, `disease_management`, `weed_control`, `physical_protection`, `shade_or_frost_cover`, `support_or_staking`, `soil_amendment`, `corrective_treatment`, `other`, `unknown`) and `ActivityDetail.Intervention`.
- `harvest.preservation_method` (nullable TEXT), reusing the `PreservationMethod` vocabulary.

Quick Log, Edit Log, timelines, plant propagation/preservation trait editors, and all `PlantingStockType` options are exposed in the UI alongside JSON garden backup support.

**Rationale**
`DEC-049` previously deferred `intervention_type` until an intervention-category vocabulary was defined. Adding `InterventionType` completes Activity subtype structured detail across all detailed activity categories (`PLANTING`, `WATERING`, `FEEDING`, `PRUNING`, `SOIL_WORK`, `INTERVENTION`), while `Harvest.preservation_method` links harvest logging directly to preservation tracking using the existing `PreservationMethod` vocabulary (`DEC-048`).

**Consequences**
- `GARDEN_DATABASE_VERSION = 31` (`AutoMigration(from = 30, to = 31)`).
- `ActivityEntity.intervention_type` and `HarvestEntity.preservation_method` are nullable, keeping existing records valid without data rewrite.
- `GardenBackupSerializer` and `BackupRecordParsers` preserve `ActivityDetail.Intervention` and `Harvest.preservationMethod`.

**Related documents**
docs/V1_DATABASE_SCHEMA.md §25, §38
docs/vocabularies/ACTIVITY_VOCABULARIES.md §3.8
docs/DECISION_LOG.md DEC-048, DEC-049

**Supersedes**
The `intervention_type` deferral in DEC-049 (item 1); item 2 of DEC-049 remains in effect.

---

**DEC-056 — Dynamic derivation of PersonalFinding records and Decision History visibility**
Date: December 2026
Status: Accepted
Area: Architecture / Recommendations & History

**Decision**
`PersonalFinding` summaries (V1_DATABASE_SCHEMA §51) are derived reactively and deterministically in-memory by `PersonalFindingsEngine` / `ObserveGardenFindings` from authoritative garden records (harvests, harvest losses, plantings, soil pH measurements, problems, experiments/links, recommendations, and user decisions), rather than persisted in a separate database table. Historical `Recommendation` snapshots (`Recommendation`, `RecommendationFactor`, `RecommendationEvidence`, and linked `UserDecision`s) are hydrated on demand via `ObserveRecommendationHistory`.

**Rationale**
Underlying garden, experiment, and decision records remain the single source of truth; deriving `PersonalFinding` dynamically avoids stale caches, migration churn, or drift when historical records are edited or archived, while every surfaced finding remains strictly anchored by non-empty `supportingRecords` provenance.

**Consequences**
- Zero Room schema changes or DAO migrations are required for decision/recommendation history and personal findings visibility.
- `DecisionHistoryScreen`, `UnifiedHistoryScreen`, `PlanDetailScreen`, and `RecommendationDetailSheet` share the same immutable snapshot and personal-findings streams with zero fabricated patterns when a garden has no recorded history.

**Related documents**
docs/V1_DATABASE_SCHEMA.md §42–51
docs/V1_SCREEN_SPECIFICATION.md §23–32
docs/DECISION_LOG.md DEC-007, DEC-011, DEC-012

**Supersedes**
No earlier decision.

---

**DEC-057 — Evidence & Citation Sources library, cross-entity citation linking, and resolved recommendation evidence**
Date: December 2026
Status: Accepted
Area: Data / Knowledge & Evidence

**Decision**
The existing `source`, `plant_source`, `measurement.source_id`, `recommendation_evidence`, and `experiment` schema (Room v31) is surfaced and edited end-to-end without schema changes via:
- `UpdateSource` and `ObserveSourceUsages` (`SourceUsageRepositoryImpl`), aggregating reverse citations (`plant_source`, `plant_relationship`, `plant_problem_relationship`, `measurement`, `recommendation_evidence`, and `experiment`) for any `Source`.
- Dedicated `SourcesScreen` (`Routes.SOURCES_PATTERN`) with search, `SourceType` and `SourceStatus` filters, `SourceEditorDialog` (creation/editing), and `SourceDetailSheet` (status curation and clickable usage backlinks to Plant Detail, Space Detail, Decision History, and Experiments).
- Reusable `SourceCitationPickerRow`, `SourcePickerDialog`, and `SourceStatusPill` components linking citations across `PlantDetailScreen`, `PlantEditorScreen`, `RecordSoilScreen`, `EditLogDialog`, `SoilOverviewScreen`, and `UnifiedHistoryScreen`.
- `ObserveRecommendationHistory` and `RecommendationSnapshotDialog` hydrating `RecommendationEvidence` items against `SourceRepository` (`ResolvedRecommendationEvidence`) with clickable navigation to `SourcesScreen` when `sourceType == SOURCE`.

**Rationale**
Reusing the existing Room v31 tables and foreign keys preserves full backward compatibility with seed content, migrations, and garden/plant-pack JSON export (`DEC-017`, `DEC-018`) while giving gardeners transparent provenance (`VERIFIED`, `PARTIALLY_VERIFIED`, `UNVERIFIED`, `DISPUTED`, `OUTDATED`) and bidirectional navigation between advice/records and their supporting sources (`DEC-011`, `DEC-012`).

**Consequences**
- Zero Room schema version bump or migration required; `GARDEN_DATABASE_VERSION` remains 31.
- Unresolved external or missing source IDs fall back gracefully to raw titles/IDs without blocking recommendation or measurement rendering.
- `SourceEditorDialog` and `SourceDetailSheet` use `DialogProperties(usePlatformDefaultWidth = false)` with bounded scrollable height (`520.dp`) and `fillMaxWidth` `FlowRow`s to prevent intrinsic-measurement oscillation inside Material 3 `AlertDialog`.

**Related documents**
docs/V1_DATABASE_SCHEMA.md §21, §24, §31, §44, §46
docs/V1_SCREEN_SPECIFICATION.md §15–20, §23–32
docs/DECISION_LOG.md DEC-011, DEC-012, DEC-017, DEC-056

**Supersedes**
No earlier decision.

---

**DEC-058 — Offline-first background reminders via WorkManager and DataStore preferences**
Date: December 2026
Status: Accepted
Area: Architecture / Background Tasks & Notifications

**Decision**
Background garden reminders run strictly offline via WorkManager (`GardenReminderWorker`, `@HiltWorker`) coordinated by `WorkManagerReminderScheduler` and `RunReminderCheckUseCase`, with device-local configuration stored in Jetpack DataStore (`DisplayPreferences`, excluded from Garden JSON export per `DEC-042`):
- Opt-in toggle (`remindersEnabled`, default `false`), cadence (`ReminderFrequency`: `DAILY`, `EVERY_THREE_DAYS`, `WEEKLY`), quiet hours (`quietHoursEnabled`, `quietHoursStartHour`, `quietHoursEndHour` supporting midnight wraparound in the garden's timezone), per-category reminder filters (`disabledReminderCategories`), cooldown tracking (`lastReminderSentAtMillis`), and deduplication (`notifiedItemSignatures`).
- Anti-fatigue candidate scoring (`EvaluateReminderCandidates`) reuses `RefreshInboxItems` rules, honours existing inbox item/category/space mutes, caps notifications per run at 3 with a grouped summary notification (`ReminderChannels`), and deep-links tapped notifications via `ReminderNotificationIntents` -> `MainActivity` -> `MyTuinNavHost`.
- Android 13+ `POST_NOTIFICATIONS` permission is requested contextually only when the user opts in inside `GardenPreferencesScreen`, with zero `INTERNET`, `SCHEDULE_EXACT_ALARM`, or foreground-service permissions.

**Rationale**
Scheduling periodic WorkManager jobs (`PeriodicWorkRequestBuilder`) without exact alarms or network constraints honours `DEC-016` (strict offline-first) and Google Play policy while reusing the canonical Inbox rules and mutes so gardeners receive consistent, non-spammy notifications. Storing notification settings and delivery state in DataStore avoids Room schema churn and keeps device notification settings separate from portable garden data (`DEC-042`).

**Consequences**
- Zero Room schema version bump or migration required; `GARDEN_DATABASE_VERSION` remains 31.
- `GardenPlannerApplication` implements `Configuration.Provider` with `HiltWorkerFactory` and disables default `WorkManagerInitializer` in `AndroidManifest.xml`.
- `GardenPreferencesScreen` and `InboxScreen` expose reminder configuration, quiet-hours editing, on-demand check triggers, and OS notification settings shortcuts in English and Afrikaans.

**Related documents**
docs/DECISION_LOG.md DEC-016, DEC-042
docs/V1_USER_EXPERIENCE.md

**Supersedes**
No earlier decision.


