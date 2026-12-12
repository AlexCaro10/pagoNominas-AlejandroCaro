package principal;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.Scanner;

/**
 * Aplicación principal encargada de coordinar la simulación del pago de
 * nóminas.
 *
 * Solicita al usuario los datos necesarios, inicia los procesos independientes
 * SubApProcFT y SubApGenFT, les comunica los parámetros correspondientes y
 * supervisa su ejecución.
 *
 * Si se produce un error durante la generación, detiene el proceso encargado
 * del procesamiento de las transferencias.
 *
 * Los resultados y mensajes del procesador se muestran por la salida estándar.
 */
public class ApPrinc {

	private static final Scanner sc = new Scanner(System.in);
	private static String ruta;
	private static String nombreFichero;
	private static int numTransferencias;
	private static int numHilos;

	private static Process procesador;
	private static Process generador;

	public static void main(String[] args) {
		ejecutar();
	}

	/**
	 * Solicita un número entero no negativo al usuario.
	 * 
	 * @param mensaje Texto que se muestra al solicitar el dato.
	 * @return Número entero introducido por el usuario.
	 */
	private static int leerEntero(String mensaje) {
		while (true) {
			System.out.println(mensaje);
			String entrada = sc.nextLine();

			try {
				int numero = Integer.parseInt(entrada);

				if (numero >= 0) {
					return numero;
				}
				System.out.println("El número no puede ser negativo.");
			} catch (NumberFormatException e) {
				System.out.println("Debes introducir un número entero.");
			}
		}
	}

	/**
	 * Solicita al usuario los datos necesarios para ejecutar las aplicaciones.
	 */
	private static void recibirDatos() {
		System.out.println("===SIMULACIÓN DE PAGO DE NÓMINAS===");

		System.out.println("Introduce la ruta.");
		ruta = sc.nextLine();

		if (ruta.isBlank()) {
			ruta = "./";
		}

		System.out.println("Introduce el nombre del fichero.");
		nombreFichero = sc.nextLine();

		if (nombreFichero.isBlank()) {
			nombreFichero = "transfer_data";
		}

		numTransferencias = leerEntero("Introduce el número de transferencias.");
		numHilos = leerEntero("Introduce el número de hilos.");
	}

	/**
	 * Inicia SubApProcFT como un proceso independiente.
	 * 
	 * @return El proceso iniciado.
	 * @throws IOException Si no se puede iniciar la aplicación.
	 */
	private static Process iniciarProcesador() throws IOException {
		String rutaJava = System.getProperty("java.home") + File.separator + "bin" + File.separator + "java";
		String classpath = System.getProperty("java.class.path");

		ProcessBuilder pb = new ProcessBuilder(rutaJava, "-cp", classpath, "procesador.SubApProcFT", ruta,
				nombreFichero, String.valueOf(numTransferencias), String.valueOf(numHilos));

		pb.redirectErrorStream(true);

		return pb.start();
	}

	/**
	 * Inicia SubApGenFT como un proceso independiente.
	 * 
	 * @return El proceso iniciado.
	 * @throws IOException Si no se puede iniciar la aplicación.
	 */
	private static Process iniciarGenerador() throws IOException {
		String rutaJava = System.getProperty("java.home") + File.separator + "bin" + File.separator + "java";

		String classpath = System.getProperty("java.class.path");

		ProcessBuilder pb = new ProcessBuilder(rutaJava, "-cp", classpath, "generador.SubApGenFT");

		pb.redirectOutput(ProcessBuilder.Redirect.INHERIT);
		pb.redirectError(ProcessBuilder.Redirect.INHERIT);

		return pb.start();
	}

	/**
	 * Envía los parámetros al proceso generador mediante su entrada estándar.
	 * 
	 * @param proceso Proceso generador al que se envían los datos.
	 * @throws IOException Si ocurre un error al enviar los parámetros.
	 */
	private static void enviarDatosGenerador(Process proceso) throws IOException {

		try (BufferedWriter escritor = new BufferedWriter(
				new OutputStreamWriter(proceso.getOutputStream(), StandardCharsets.UTF_8))) {

			escritor.write(ruta);
			escritor.newLine();

			escritor.write(nombreFichero);
			escritor.newLine();

			escritor.write(String.valueOf(numTransferencias));
			escritor.newLine();
		}
	}

	/**
	 * Comprueba el resultado del generador y detiene el procesador si ha fallado.
	 * 
	 * @return true si la generación ha terminado correctamente.
	 * @throws InterruptedException Si se interrumpe la espera.
	 */
	private static boolean comprobarGenerador() throws InterruptedException {
		int codigoSalida = generador.waitFor();

		if (codigoSalida != 0) {
			System.out.println("Error en la generación del fichero");
			System.out.println("Código de salida: " + codigoSalida);

			procesador.destroy();
			return false;
		}
		System.out.println("Fichero generado correctamente.");
		return true;
	}

	/**
	 * Lee y muestra los mensajes del proceso procesador.
	 * 
	 * @param proceso Proceso cuya salida se va a leer.
	 */
	private static void leerSalidaProcesador(Process proceso) {

		try (BufferedReader lector = new BufferedReader(
				new InputStreamReader(proceso.getInputStream(), StandardCharsets.UTF_8))) {

			String linea;

			while ((linea = lector.readLine()) != null) {
				System.out.println("[PROCESADOR] " + linea);
			}

		} catch (IOException e) {
			System.out.println("Error al leer la salida del procesador.");
		}
	}

	/**
	 * Coordina la ejecución completa de la aplicación.
	 *
	 * Recoge los datos del usuario, inicia primero el procesador y después el
	 * generador. Envía los parámetros al generador, comprueba su resultado y espera
	 * a que finalice el procesamiento.
	 *
	 * Si se produce una excepción de entrada/salida o una interrupción, intenta
	 * detener los procesos que continúen activos.
	 */
	private static void ejecutar() {
		recibirDatos();

		try {
			procesador = iniciarProcesador();
			System.out.println("Procesador iniciado correctamente.");

			Thread lectorProcesador = new Thread(() -> leerSalidaProcesador(procesador));
			lectorProcesador.start();

			generador = iniciarGenerador();
			System.out.println("Generador iniciado correctamente.");

			enviarDatosGenerador(generador);

			if (!comprobarGenerador()) {
				lectorProcesador.join();
				return;
			}
			int codigoProcesador = procesador.waitFor();

			if (codigoProcesador != 0) {
				System.out.println("Error durante el procesamiento");
			} else {
				System.out.println("Procesamiento finalizado correctamente.");
			}
			lectorProcesador.join();
		} catch (IOException e) {
			System.out.println("Error al iniciar o comunicar los procesos.");
			e.printStackTrace();

			if (procesador != null && procesador.isAlive()) {
				procesador.destroy();
			}
			if (generador != null && generador.isAlive()) {
				generador.destroy();
			}
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			if (procesador != null && procesador.isAlive()) {
				procesador.destroy();
			}

			if (generador != null && generador.isAlive()) {
				generador.destroy();
			}
			System.out.println("La aplicación se ha interrumpido.");
		}
	}
}
