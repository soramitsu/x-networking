import SwiftUI
import basic

struct ContentView: View {
	var body: some View {
		Text("x-networking (\(ActualInfoKt.platform()))")
	}
}

struct ContentView_Previews: PreviewProvider {
	static var previews: some View {
		ContentView()
	}
}
