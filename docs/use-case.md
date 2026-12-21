# Student use cases

```mermaid
flowchart TB
    Student((Student)) --> Register[Register / log in]
    Student --> Interview[Request adaptive question]
    Interview --> Typed[Type answer]
    Interview --> Speech[Record answer]
    Typed --> Result[Read accuracy, clarity and feedback]
    Speech --> Result
    Result --> Cause[Inspect foundational gaps]
    Cause --> Path[Follow ordered study path]
    Path --> Interview
    Student --> Progress[Review dashboard and history]
    Tutor((Local curriculum maintainer)) --> Catalog[Authenticated catalog CRUD]
```

The local academic application has one authenticated role. Catalog mutation routes
are available to signed-in users for syllabus demonstrations; do not expose this
shared-curriculum editing model as a public multi-tenant service without adding roles.
