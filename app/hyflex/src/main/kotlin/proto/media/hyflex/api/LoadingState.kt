package proto.media.hyflex.api

import proto.media.hyflex.navigation.NavigationTransaction

data class LoadingState(val isLoading: Boolean, val progress: Int) {
    companion object {
        val IDLE = LoadingState(isLoading = false, progress = 0)

        private const val PROGRESS_OF_A_STOPPED_LOAD = 100

        fun of(transaction: NavigationTransaction?, progress: Int): LoadingState {
            val inFlight = transaction != null && !transaction.isTerminal && progress < PROGRESS_OF_A_STOPPED_LOAD
            return if (inFlight) LoadingState(true, progress) else IDLE
        }
    }
}
