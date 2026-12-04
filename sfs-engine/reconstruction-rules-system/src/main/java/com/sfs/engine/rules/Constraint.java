package com.sfs.engine.rules;

public sealed interface Constraint
        permits RequiredFactConstraint, RequiredEntityConstraint, RelationshipConstraint,
        StructureConstraint, ContentConstraint, OrderingConstraint, ValidationConstraint,
        ForbiddenContentConstraint {
}
