package com.treasuryflow.dto.response;

/** A compact pointer to a related record: its id and a display name. */
public record NamedRef(Long id, String name) {
}
