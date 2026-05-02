package br.com.tradutela.data

import br.com.tradutela.model.SessionStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SessionStatusRepository {
    private val mutableStatus = MutableStateFlow(SessionStatus())
    val status: StateFlow<SessionStatus> = mutableStatus.asStateFlow()

    fun update(transform: (SessionStatus) -> SessionStatus) {
        mutableStatus.value = transform(mutableStatus.value)
    }

    fun reset() {
        mutableStatus.value = SessionStatus()
    }
}
