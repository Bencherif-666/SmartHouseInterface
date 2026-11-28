import java.io.*;
import java.net.*;
import java.util.Scanner;

public class alarm {
    private static Process player; // the sound currently playing

    public static void main(String[] args) throws IOException {
        ServerSocket server = new ServerSocket(5000);
        System.out.println("Listening on port 5000. Type q then Enter to stop.");

        // waits for q in the background
        Thread quit = new Thread(() -> {
            Scanner keyboard = new Scanner(System.in);
            while (keyboard.hasNextLine()) {
                if (keyboard.nextLine().trim().equalsIgnoreCase("q")) {
                    stopSound();
                    System.out.println("Stopped.");
                    System.exit(0);
                }
            }
        });
        quit.start();

        // waits for messages
        while (true) {
            try (Socket client = server.accept()) {
                client.setSoTimeout(3000);
                BufferedReader in = new BufferedReader(
                        new InputStreamReader(client.getInputStream()));

                if ("ALARM".equals(in.readLine())) {
                    System.out.println("Siren goes !");
                    playSound();
                }
            } catch (IOException e) {
                System.out.println("Error: " + e.getMessage());
            }
        }
    }

    private static synchronized void playSound() throws IOException {
        stopSound(); // prevents two sounds from overlapping
        player = new ProcessBuilder("play-audio", "alert.mp3")
                .redirectOutput(ProcessBuilder.Redirect.INHERIT)
                .redirectError(ProcessBuilder.Redirect.INHERIT)
                .start();
    }

    private static synchronized void stopSound() {
        if (player != null) {
            player.destroy();
        }
    }
}
