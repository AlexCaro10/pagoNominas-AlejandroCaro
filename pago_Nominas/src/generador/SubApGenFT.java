package generador;

import java.io.*;
import java.util.*;
import utilidades.Constantes;

/**
 * Aplicación encargada de generar el fichero de transferencias bancarias.
 *
 * Recibe los datos necesarios, genera las cuentas y los importes de forma
 * aleatoria y los guarda en un fichero. Antes de escribirlo crea un fichero de
 * bloqueo para evitar que el procesador lo lea mientras se está generando.
 *
 * También comprueba si se produce un error simulado durante la ejecución.
 *
 * Los datos del fichero de transferencias se guardan utilizando el delimitador
 * establecido en el archivo de configuración.
 */
public class SubApGenFT {

	private static final Random random = new Random();
	private static String ruta;
	private static String nombreFichero;
	private static int numTransferencias;
	private static final Properties propiedades = new Properties();
	private static String delimitador;
	private static String nombreFicheroBloqueo;

	public static void main(String[] args) {
		ejecutar();

	}

	/**
	 * Espera un tiempo aleatorio de entre 1 y 5 segundos.
	 *
	 * @throws InterruptedException Si se interrumpe la espera.
	 */
	private static void esperarTiempoRandom() throws InterruptedException {
		int segundos = random.nextInt(Constantes.TIEMPO_MAXIMO_ESPERA - Constantes.TIEMPO_MINIMO_ESPERA + 1)
				+ Constantes.TIEMPO_MINIMO_ESPERA;
		Thread.sleep(segundos * Constantes.MILISEGUNDOS_POR_SEGUNDO);
	}

	/**
	 * Comprueba si se produce un error simulado, que tiene un 30% de probabilidades
	 * de ocurrir.
	 *
	 * @return true si se produce el error y false si no ocurre.
	 */
	private static boolean comprobarError() {
		int numRand = random.nextInt(Constantes.VALOR_MAXIMO_ERROR - Constantes.VALOR_MINIMO_ERROR + 1)
				+ Constantes.VALOR_MINIMO_ERROR;
		if (numRand <= Constantes.PROBABILIDAD_ERROR) {
			return true;
		} else {
			return false;
		}
	}

	/**
	 * Recoge los datos necesarios para generar el fichero. Comprueba que el número
	 * de transferencias introducido sea válido.
	 */
	private static void recibirParametros() {
		Scanner sc = new Scanner(System.in);
		System.out.println("Introduce la ruta:");
		ruta = sc.nextLine();
		System.out.println("Introduce el nombre del fichero:");
		nombreFichero = sc.nextLine();
		System.out.println("Introduce el número de transferencias:");
		if (sc.hasNextInt()) {
			numTransferencias = sc.nextInt();

			if (numTransferencias < 0) {
				System.out.println("El número de transferencias no puede ser negativo.");
				System.exit(Constantes.ERROR_PARAMETROS);
			}
		} else {
			System.out.println("Debes introducir un número entero.");
			System.exit(Constantes.ERROR_PARAMETROS);
		}
	}

	/**
	 * Crea el fichero de transferencias y escribe los datos generados.
	 *
	 * Primero crea el fichero de bloqueo y después el fichero de transferencias.
	 * Cuando termina la escritura, elimina el bloqueo. Si se produce algún error,
	 * elimina el fichero de transferencias incompleto.
	 *
	 * @return true si el fichero se ha generado correctamente y false si ocurre
	 *         algún problema.
	 * @throws InterruptedException Si se interrumpe la espera entre transferencias.
	 */
	private static boolean generarFichero() throws InterruptedException {
		File ficheroBloqueo = new File(ruta, nombreFicheroBloqueo);
		File ficheroTrans = new File(ruta, nombreFichero);
		boolean bloqueoCreado = false;
		boolean ficheroCreado = false;
		boolean generacionCorrecta = false;
		if (ficheroTrans.exists()) {
			System.out.println("El fichero ya existe.");
			return false;
		}
		try {
			bloqueoCreado = ficheroBloqueo.createNewFile();
			if (!bloqueoCreado) {
				System.out.println("No se ha podido crear el archivo de bloqueo.");
				return false;
			}
			boolean creadoTrans = ficheroTrans.createNewFile();
			ficheroCreado = creadoTrans;
			if (!creadoTrans) {
				System.out.println("No se ha podido crear el fichero de transferencias.");
				return false;
			}
			try (BufferedWriter escritor = new BufferedWriter(new FileWriter(ficheroTrans))) {
				for (int i = 0; i < numTransferencias; i++) {
					String cuenta = generarCuenta();
					Double importe = generarImporte();
					escritor.write(cuenta + delimitador + String.format(Locale.US, "%.2f", importe));
					escritor.newLine();
					Thread.sleep(10);
				}
			}
			generacionCorrecta = true;
			return true;
		} catch (IOException e) {
			e.printStackTrace();
			return false;
		} finally {

			if (ficheroCreado && !generacionCorrecta) {
				ficheroTrans.delete();
			}
			if (bloqueoCreado) {
				ficheroBloqueo.delete();
			}
		}
	}

	/**
	 * Carga los valores del fichero de configuración.
	 *
	 * Obtiene el delimitador y el nombre del fichero de bloqueo.
	 *
	 * @return true si la configuración se carga correctamente y false si ocurre un
	 *         error.
	 */
	private static boolean cargarConfiguracion() {
		try (FileInputStream entrada = new FileInputStream("transferencias.properties")) {
			propiedades.load(entrada);
			delimitador = propiedades.getProperty("delimitador", ";");
			nombreFicheroBloqueo = propiedades.getProperty("fichero.bloqueo", "transferencias.bloqueo");
			return true;
		} catch (IOException e) {
			e.printStackTrace();
			return false;
		}
	}

	/**
	 * Genera una cuenta bancaria de 9 dígitos. El primer dígito puede ser 1 o 2 y
	 * el resto es aleatorio.
	 *
	 * @return Cuenta bancaria generada.
	 */
	private static String generarCuenta() {
		int primerDigito = random.nextInt(Constantes.DIGITO_CUENTA_MAXIMO - Constantes.DIGITO_CUENTA_MINIMO + 1)
				+ Constantes.DIGITO_CUENTA_MINIMO;
		int restoDigitos = random.nextInt(Constantes.RESTO_CUENTA_MAXIMO - Constantes.RESTO_CUENTA_MINIMO + 1)
				+ Constantes.RESTO_CUENTA_MINIMO;
		return primerDigito + String.valueOf(restoDigitos);
	}

	/**
	 * Genera un importe aleatorio entre el mínimo y el máximo establecidos en las
	 * constantes.
	 *
	 * @return Importe generado con dos decimales.
	 */
	private static double generarImporte() {
		int importeCentimos = random.nextInt(Constantes.IMPORTE_MAXIMO - Constantes.IMPORTE_MINIMO + 1)
				+ Constantes.IMPORTE_MINIMO;
		return (double) importeCentimos / 100;
	}

	/**
	 * Coordina los pasos necesarios para generar el fichero de transferencias.
	 *
	 * Carga la configuración, espera el tiempo establecido, comprueba si se produce
	 * un error simulado, recoge los parámetros y genera el fichero. Si ocurre algún
	 * error, finaliza la aplicación con el código correspondiente.
	 */
	public static void ejecutar() {
		System.out.println("Iniciando aplicación...");
		if (!cargarConfiguracion()) {
			System.exit(Constantes.ERROR_CONFIGURACION);
		}
		try {
			esperarTiempoRandom();
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			System.exit(Constantes.ERROR_INTERRUPCION);
		}
		if (comprobarError()) {
			System.exit(Constantes.ERROR_SIMULADO);
		}
		recibirParametros();
		try {
			if (!generarFichero()) {
				System.exit(Constantes.ERROR_GENERACION);
			}
			System.out.println("Fichero creado correctamente.");

		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			System.exit(Constantes.ERROR_INTERRUPCION);
		}
	}

}
