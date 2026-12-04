package proto.media.fiezta.browser.sample

import proto.media.fiezta.browser.phone.PhoneBrowserFragment

class SamplePhoneBrowserFragment : PhoneBrowserFragment() {

    private val keyReceiver = SampleKeyReceiver { fieztaBrowser }

    override fun onStart() {
        super.onStart()
        keyReceiver.register(requireContext())
    }

    override fun onStop() {
        keyReceiver.unregister(requireContext())
        super.onStop()
    }
}
