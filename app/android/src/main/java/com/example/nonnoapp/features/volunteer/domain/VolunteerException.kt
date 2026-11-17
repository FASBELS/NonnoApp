package com.example.nonnoapp.features.volunteer.domain

enum class VolunteerFailure {
    SESSION_EXPIRED,
    ACCESS_DENIED,
    REQUEST_UNAVAILABLE,
    REQUEST_CONFLICT,
    SERVER_ERROR,
}

class VolunteerException(val reason: VolunteerFailure, message: String, cause: Throwable? = null) :
    Exception(message, cause)
