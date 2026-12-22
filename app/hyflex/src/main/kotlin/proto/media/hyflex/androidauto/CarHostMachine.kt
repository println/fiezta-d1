package proto.media.hyflex.androidauto

enum class CarHostState { NO_VIEW, ON_SCREEN, IN_BACKGROUND_WINDOW }

enum class CarHostEvent { LEFT_WITHOUT_SCREEN, ATTACHED_TO_SCREEN, VIEW_DESTROYED }

enum class CarHostEffect { NONE, HOST_IN_BACKGROUND_WINDOW, RELEASE_BACKGROUND_WINDOW }

data class CarHostTransition(val state: CarHostState, val effect: CarHostEffect)

object CarHostMachine {

    fun next(state: CarHostState, event: CarHostEvent): CarHostTransition = when (event) {
        CarHostEvent.LEFT_WITHOUT_SCREEN ->
            CarHostTransition(CarHostState.IN_BACKGROUND_WINDOW, CarHostEffect.HOST_IN_BACKGROUND_WINDOW)
        CarHostEvent.ATTACHED_TO_SCREEN ->
            CarHostTransition(CarHostState.ON_SCREEN, CarHostEffect.NONE)
        CarHostEvent.VIEW_DESTROYED -> CarHostTransition(
            CarHostState.NO_VIEW,
            if (state == CarHostState.NO_VIEW) CarHostEffect.NONE else CarHostEffect.RELEASE_BACKGROUND_WINDOW
        )
    }
}
