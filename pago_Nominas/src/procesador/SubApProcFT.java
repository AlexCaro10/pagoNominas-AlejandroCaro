package procesador;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.util.Locale;
import java.util.Properties;
import java.util.Vector;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

import modelo.Transferencia;
import utilidades.Constantes;

/**
 * Aplicación encargada de procesar las transferencias bancarias generadas por
 * SubApGenFT.
 *
 * Espera a que exista el fichero de transferencias y a que desaparezca el
 * fichero de bloqueo. Una vez disponible, carga las transferencias, calcula el
 * saldo inicial y crea un conjunto de hilos para procesarlas.
 *
 * Clasifica las transferencias en internas, externas o sin saldo, escribiendo
 * cada una en el fichero de salida correspondiente.
 *
 * Finalmente, muestra las estadísticas individuales de cada hilo y el resumen
 * global del procesamiento.
 */
public class SubApProcFT {

	private static final Properties propiedades = new Properties();

	private static String ruta;
	private static String nombreFichero;
	private static int numTransferencias;
	private static int numHilos;

	private static String delimitador;
	private static String nombreFicheroBloqueo;
	private static String nombreFicheroInternas;
	private static String nombreFicheroExternas;
	private static String nombreFicheroSinSaldo;

	private static BufferedWriter escritorInternas;
	private static BufferedWriter escritorExternas;
	private static BufferedWriter escritorSinSaldo;

	private static Vector<ProcesadorHilo> estadisticasHilos = new Vector<>();

	private static Vector<Transferencia> transferencias = new Vector<>();

	private static double saldoInicial;

	public static void main(String[] args) {
		boolean correcto = ejecutar(args);

		if (correcto) {
			System.exit(Constantes.CODIGO_EXITO);
		} else {
			System.exit(Constantes.ERROR_PROCESAMIENTO);
		}
	}

	/**
	 * Carga los valores de configuración del fichero transferencias.properties.
	 *
	 * Obtiene el delimitador, el nombre del fichero de bloqueo y los nombres de los
	 * tres ficheros de salida. Si alguna propiedad no existe, utiliza el valor
	 * predeterminado correspondiente.
	 *
	 * @return true si la configuración se ha cargado correctamente, false si se
	 *         produce un error de entrada/salida.
	 */
	private static boolean cargarConfig() {
		try (FileInputStream entrada = new FileInputStream("transferencias.properties")) {
			propiedades.load(entrada);
			delimitador = propiedades.getProperty("delimitador", ";");
			nombreFicheroBloqueo = propiedades.getProperty("fichero.bloqueo", "transferencias.bloqueo");
			nombreFicheroInternas = propiedades.getProperty("fichero.internas", "transferencias_internas.txt");
			nombreFicheroExternas = propiedades.getProperty("fichero.externas", "transferencias_externas.txt");
			nombreFicheroSinSaldo = propiedades.getProperty("fichero.sin.saldo", "transferencias_sin_saldo.txt");
			return true;
		} catch (IOException e) {
			e.printStackTrace();
			return false;
		}
	}

	/**
	 * Recibe y valida los argumentos de entrada de la aplicación.
	 *
	 * Comprueba que se hayan recibido los cuatro parámetros necesarios y que los
	 * valores numéricos sean enteros no negativos.
	 *
	 * @param args Argumentos recibidos desde la aplicación principal.
	 * @return true si los parámetros son válidos, false en caso contrario.
	 */
	private static boolean recibirParametros(String[] args) {
		if (args.length != 4) {
			System.out.println("Número de parámetro incorrecto.");
			return false;
		}
		ruta = args[0];
		nombreFichero = args[1];

		try {
			numTransferencias = Integer.parseInt(args[2]);
			numHilos = Integer.parseInt(args[3]);
			if (numTransferencias < 0 || numHilos < 0) {
				System.out.println("Los valores no pueden ser negativos.");
				return false;
			}
			return true;
		} catch (NumberFormatException e) {
			System.out.println("Los números deben ser enteros.");
			return false;

		}
	}

	/**
	 * Espera hasta que el fichero de transferencias esté disponible.
	 *
	 * Comprueba periódicamente que el fichero exista y que no haya ningún fichero
	 * de bloqueo. Mientras alguna de estas condiciones no se cumpla, espera un
	 * segundo antes de volver a comprobarlo.
	 *
	 * @return true cuando el fichero está disponible.
	 * @throws InterruptedException Si se interrumpe la espera.
	 */
	private static boolean esperarFichero() throws InterruptedException {

		File fichero = new File(ruta, nombreFichero);
		File bloqueo = new File(ruta, nombreFicheroBloqueo);

		System.out.println("Esperando al fichero de transferencias...");

		while (!fichero.exists() || bloqueo.exists()) {
			Thread.sleep(1000);
		}
		System.out.println("Fichero de transferencia recibido.");
		return true;
	}

	/**
	 * Lee el fichero de transferencias y carga sus datos en memoria.
	 *
	 * Comprueba que cada línea tenga dos campos, que la cuenta bancaria tenga nueve
	 * dígitos y que el importe se encuentre dentro de los límites establecidos.
	 *
	 * También verifica que el número de transferencias leídas coincida con el
	 * número esperado recibido como argumento.
	 *
	 * @return true si todas las transferencias son válidas, false si existe algún
	 *         error de formato, lectura o cantidad.
	 */
	private static boolean cargarTransferencias() {
		File fichero = new File(ruta, nombreFichero);

		try (BufferedReader lector = new BufferedReader(new FileReader(fichero))) {

			String linea;
			while ((linea = lector.readLine()) != null) {
				String[] campos = linea.split(Pattern.quote(delimitador), -1);

				if (campos.length != 2) {
					System.out.println("El formato de la línea " + linea + " es incorrecto.");
					return false;
				}
				String cuenta = campos[0];

				if (!cuenta.matches("[12][0-9]{8}")) {
					System.out.println("Cuenta bancaria incorrecta: " + cuenta);
					return false;
				}

				double importe;

				try {
					importe = Double.parseDouble(campos[1]);
				} catch (NumberFormatException e) {
					System.out.println("Formato incorrecto en la línea " + linea);
					return false;
				}
				if (importe < Constantes.IMPORTE_MINIMO / 100 || importe > Constantes.IMPORTE_MAXIMO / 100) {
					System.out.println("Importe fuera de los límites: " + importe);
					return false;
				}

				Transferencia transferencia = new Transferencia(cuenta, importe);
				transferencias.add(transferencia);
			}

		} catch (IOException e) {
			e.printStackTrace();
			return false;
		}

		if (transferencias.size() == 0 && numTransferencias > 0) {
			System.out.println("El fichero de transferencias está vacío.");
			return false;
		}
		if (transferencias.size() != numTransferencias) {
			System.out.println("El número de transferencias no coincide con el esperado.");
			return false;
		}

		return true;

	}

	/**
	 * Calcula el saldo inicial disponible para realizar los pagos.
	 *
	 * Genera un importe aleatorio dentro del rango establecido y lo multiplica por
	 * el número de transferencias.
	 */
	private static void calcularsaldoInicial() {
		int importeAleatorio = ThreadLocalRandom.current().nextInt(Constantes.IMPORTE_MINIMO,
				Constantes.IMPORTE_MAXIMO + 1);
		saldoInicial = (importeAleatorio / 100.0) * numTransferencias;
	}

	/**
	 * Comprueba si existe saldo suficiente para realizar una transferencia.
	 *
	 * El método está sincronizado para evitar que varios hilos modifiquen
	 * simultáneamente el saldo compartido.
	 *
	 * @param importe Importe que se desea descontar.
	 * @return true si existe saldo suficiente y se realiza el descuento, false si
	 *         el saldo disponible no es suficiente.
	 */
	public static synchronized boolean descontarSaldo(double importe) {

		if (saldoInicial >= importe) {
			saldoInicial -= importe;
			return true;
		}
		return false;
	}

	/**
	 * Abre los tres ficheros de salida para almacenar las transferencias.
	 *
	 * Los ficheros se crean en la ruta indicada y se sobrescriben si ya existían.
	 *
	 * @return true si los tres ficheros se han abierto correctamente, false si se
	 *         produce un error de entrada/salida.
	 */
	public static boolean abrirFicherosSalida() {
		try {
			escritorInternas = new BufferedWriter(new FileWriter(new File(ruta, nombreFicheroInternas)));
			escritorExternas = new BufferedWriter(new FileWriter(new File(ruta, nombreFicheroExternas)));
			escritorSinSaldo = new BufferedWriter(new FileWriter(new File(ruta, nombreFicheroSinSaldo)));

			return true;

		} catch (IOException e) {
			e.printStackTrace();
			return false;
		}
	}

	/**
	 * Escribe una transferencia en el fichero de salida correspondiente.
	 *
	 * Las transferencias sin saldo se almacenan en su propio fichero. Las
	 * transferencias pagadas se clasifican según sean internas o externas.
	 *
	 * El método está sincronizado para evitar escrituras simultáneas sobre los
	 * mismos escritores.
	 *
	 * @param transferencia Transferencia que se desea almacenar.
	 * @param interna       Indica si la cuenta bancaria es interna.
	 * @param pagada        Indica si la transferencia se ha podido pagar.
	 * @return true si la escritura se realiza correctamente, false si se produce un
	 *         error de entrada/salida.
	 */
	public static synchronized boolean escribirTransferencia(Transferencia transferencia, boolean interna,
			boolean pagada) {

		try {
			BufferedWriter escritor;

			if (!pagada) {
				escritor = escritorSinSaldo;
			} else if (interna) {
				escritor = escritorInternas;
			} else {
				escritor = escritorExternas;
			}
			escritor.write(transferencia.getCuenta() + delimitador
					+ String.format(Locale.US, "%.2f", transferencia.getImporte()));

			escritor.newLine();
			return true;
		} catch (IOException e) {
			e.printStackTrace();
			return false;
		}
	}

	/**
	 * Cierra los escritores utilizados para generar los ficheros de salida.
	 *
	 * Comprueba que cada escritor haya sido inicializado antes de cerrarlo. Se
	 * utiliza al finalizar el procesamiento para liberar los recursos.
	 */
	private static void cerrarFicherosSalida() {
		try {
			if (escritorInternas != null) {
				escritorInternas.close();
			}
			if (escritorExternas != null) {
				escritorExternas.close();
			}

			if (escritorSinSaldo != null) {
				escritorSinSaldo.close();
			}

		} catch (IOException e) {
			e.printStackTrace();
		}
	}

	/**
	 * Crea y coordina el conjunto de hilos encargados de procesar las
	 * transferencias.
	 *
	 * Utiliza un ExecutorService con un número fijo de hilos. Cada hilo dispone de
	 * su propio objeto de estadísticas y comparte la colección de transferencias
	 * pendientes.
	 *
	 * Si no hay hilos disponibles, solo permite continuar cuando no existen
	 * transferencias que procesar.
	 *
	 * @return true si el procesamiento finaliza correctamente, false si se produce
	 *         una interrupción o no hay hilos disponibles.
	 */
	private static boolean ejecutarProcesamiento() {
		if (numHilos == 0) {
			if (transferencias.isEmpty()) {
				return true;
			}
			System.out.println("No se pueden procesar transferencias sin hilos");
			return false;
		}
		ExecutorService ejecutor = Executors.newFixedThreadPool(numHilos);

		try {
			for (int i = 0; i < numHilos; i++) {
				ProcesadorHilo estadisticas = new ProcesadorHilo();
				estadisticasHilos.add(estadisticas);

				ProcesadorTransferencias trabajador = new ProcesadorTransferencias(transferencias, estadisticas);

				ejecutor.execute(trabajador);
			}
			ejecutor.shutdown();
			ejecutor.awaitTermination(1, TimeUnit.DAYS);
			return true;
		} catch (InterruptedException e) {
			ejecutor.shutdownNow();
			Thread.currentThread().interrupt();
			return false;
		}
	}

	/**
	 * Muestra las estadísticas individuales de cada hilo y calcula los resultados
	 * globales del procesamiento.
	 *
	 * Suma las transferencias procesadas, los importes procesados y pagados, y los
	 * contadores de transferencias internas, externas y sin saldo.
	 */
	private static void mostrarEstadisticas() {

		int totalProcesadas = 0;
		double totalProcesado = 0;
		double totalPagado = 0;

		int totalInternas = 0;
		int totalExternas = 0;
		int totalSinSaldo = 0;

		System.out.println("\n========== ESTADÍSTICAS ==========");

		for (int i = 0; i < estadisticasHilos.size(); i++) {

			ProcesadorHilo estadisticas = estadisticasHilos.get(i);

			System.out.println("\nHilo " + (i + 1));
			System.out.println("Transferencias procesadas: " + estadisticas.getTransferenciasProcesadas());
			System.out.printf(Locale.US, "Importe procesado: %.2f €%n", estadisticas.getImporteProcesado());
			System.out.printf(Locale.US, "Importe pagado: %.2f €%n", estadisticas.getImportePagado());
			System.out.println("Internas: " + estadisticas.getTransferenciasInternas());
			System.out.println("Externas: " + estadisticas.getTransferenciasExternas());
			System.out.println("Sin saldo: " + estadisticas.getTransferenciasSinSaldo());

			totalProcesadas += estadisticas.getTransferenciasProcesadas();
			totalProcesado += estadisticas.getImporteProcesado();
			totalPagado += estadisticas.getImportePagado();

			totalInternas += estadisticas.getTransferenciasInternas();
			totalExternas += estadisticas.getTransferenciasExternas();
			totalSinSaldo += estadisticas.getTransferenciasSinSaldo();
		}

		System.out.println("\n========== RESUMEN GLOBAL ==========");
		System.out.println("Total procesadas: " + totalProcesadas);
		System.out.printf(Locale.US, "Importe procesado: %.2f €%n", totalProcesado);
		System.out.printf(Locale.US, "Importe pagado: %.2f €%n", totalPagado);
		System.out.println("Internas: " + totalInternas);
		System.out.println("Externas: " + totalExternas);
		System.out.println("Sin saldo: " + totalSinSaldo);
	}

	/**
	 * Coordina el procesamiento completo de las transferencias.
	 *
	 * Carga la configuración, valida los parámetros, espera al fichero de
	 * transferencias, carga sus datos y calcula el saldo inicial. Después abre los
	 * ficheros de salida, ejecuta los hilos y muestra las estadísticas obtenidas.
	 *
	 * Los escritores se cierran al finalizar, tanto si el procesamiento termina
	 * correctamente como si se produce algún error.
	 *
	 * @param args Argumentos de entrada recibidos desde la aplicación principal.
	 * @return true si todo el procesamiento finaliza correctamente, false si se
	 *         produce algún error.
	 */
	private static boolean ejecutar(String[] args) {

		if (!cargarConfig()) {
			return false;
		}

		try {
			if (!recibirParametros(args)) {
				return false;
			}

			esperarFichero();

			if (!cargarTransferencias()) {
				return false;
			}

			calcularsaldoInicial();

			if (!abrirFicherosSalida()) {
				return false;
			}

			if (!ejecutarProcesamiento()) {
				return false;
			}
			mostrarEstadisticas();
			return true;

		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return false;

		} finally {
			cerrarFicherosSalida();
		}
	}

}
