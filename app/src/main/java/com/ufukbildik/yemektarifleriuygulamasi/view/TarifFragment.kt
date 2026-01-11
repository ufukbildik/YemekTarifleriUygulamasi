package com.ufukbildik.yemektarifleriuygulamasi.view

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.navigation.Navigation
import androidx.room.Room
import com.google.android.material.snackbar.Snackbar
import com.ufukbildik.yemektarifleriuygulamasi.R
import com.ufukbildik.yemektarifleriuygulamasi.databinding.FragmentTarifBinding
import com.ufukbildik.yemektarifleriuygulamasi.model.Tarif
import com.ufukbildik.yemektarifleriuygulamasi.roomdb.TarifDAO
import com.ufukbildik.yemektarifleriuygulamasi.roomdb.TarifDatabase
import io.reactivex.rxjava3.android.schedulers.AndroidSchedulers
import io.reactivex.rxjava3.disposables.CompositeDisposable
import io.reactivex.rxjava3.schedulers.Schedulers
import java.io.ByteArrayOutputStream
import java.io.IOException

private lateinit var permissionLauncher: ActivityResultLauncher<String>
private lateinit var activityResultLauncher: ActivityResultLauncher<Intent>

private lateinit var db: TarifDatabase
private lateinit var tarifDao: TarifDAO
private var tarifFromListe: Tarif? = null
private val mDisposable = CompositeDisposable()
private var secilenBitmap: Bitmap? = null
private var secilenGorsel: Uri? = null

class TarifFragment : Fragment() {

    private var _binding: FragmentTarifBinding? = null
    private val binding get() = _binding!!

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        registerLauncher()

        db = Room.databaseBuilder(
            requireContext(),
            TarifDatabase::class.java,
            "Tarifler"
        ).build()

        tarifDao = db.tarifDao()
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentTarifBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.kaydetButton.setOnClickListener { kaydet(it) }
        binding.silButton.setOnClickListener { sil(it) }
        binding.imageView.setOnClickListener { gorselSec(it) }

        arguments?.let { bundle ->
            val bilgi = bundle.getString("bilgi") ?: "yeni"

            if (bilgi == "yeni") {
                binding.silButton.isEnabled = false
                binding.kaydetButton.isEnabled = true
            } else {
                binding.silButton.isEnabled = true
                binding.kaydetButton.isEnabled = false

                val id = bundle.getInt("id", -1)
                if (id != -1) {
                    mDisposable.add(
                        tarifDao.findById(id)
                            .subscribeOn(Schedulers.io())
                            .observeOn(AndroidSchedulers.mainThread())
                            .subscribe(this::handleResponse)
                    )
                }
            }
        }
    }

    private fun handleResponse(tarif: Tarif) {
        tarifFromListe = tarif
        binding.isimText.setText(tarif.isim)
        binding.malzemeText.setText(tarif.malzeme)

        val bitmap =
            BitmapFactory.decodeByteArray(tarif.gorsel, 0, tarif.gorsel.size)
        binding.imageView.setImageBitmap(bitmap)
    }

    fun kaydet(view: View) {
        val isim = binding.isimText.text.toString()
        val malzeme = binding.malzemeText.text.toString()

        secilenBitmap?.let {
            val kucukBitmap = kucukBitmapOlustur(it, 300)
            val outputStream = ByteArrayOutputStream()
            kucukBitmap.compress(Bitmap.CompressFormat.PNG, 50, outputStream)

            val tarif = Tarif(
                isim = isim,
                malzeme = malzeme,
                gorsel = outputStream.toByteArray()
            )

            mDisposable.add(
                tarifDao.insert(tarif)
                    .subscribeOn(Schedulers.io())
                    .observeOn(AndroidSchedulers.mainThread())
                    .subscribe {
                        Navigation.findNavController(requireView())
                            .navigate(R.id.action_tarifFragment_to_listeFragment)
                    }
            )
        }
    }

    fun sil(view: View) {
        tarifFromListe?.let {
            mDisposable.add(
                tarifDao.delete(it)
                    .subscribeOn(Schedulers.io())
                    .observeOn(AndroidSchedulers.mainThread())
                    .subscribe {
                        Navigation.findNavController(requireView())
                            .navigate(R.id.action_tarifFragment_to_listeFragment)
                    }
            )
        }
    }

    fun gorselSec(view: View) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            izinKontrol(
                Manifest.permission.READ_MEDIA_IMAGES,
                view
            )
        } else {
            izinKontrol(
                Manifest.permission.READ_EXTERNAL_STORAGE,
                view
            )
        }
    }

    private fun izinKontrol(izin: String, view: View) {
        if (ContextCompat.checkSelfPermission(
                requireContext(),
                izin
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            if (ActivityCompat.shouldShowRequestPermissionRationale(
                    requireActivity(),
                    izin
                )
            ) {
                Snackbar.make(view, "Galeri için izin gerekli", Snackbar.LENGTH_INDEFINITE)
                    .setAction("İzin ver") {
                        permissionLauncher.launch(izin)
                    }.show()
            } else {
                permissionLauncher.launch(izin)
            }
        } else {
            galeriyeGit()
        }
    }

    private fun galeriyeGit() {
        val intent =
            Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
        activityResultLauncher.launch(intent)
    }

    private fun registerLauncher() {

        activityResultLauncher =
            registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
                if (result.resultCode == AppCompatActivity.RESULT_OK) {
                    secilenGorsel = result.data?.data

                    try {
                        secilenGorsel?.let { uri ->
                            secilenBitmap =
                                if (Build.VERSION.SDK_INT >= 28) {
                                    val source = ImageDecoder.createSource(
                                        requireActivity().contentResolver,
                                        uri
                                    )
                                    ImageDecoder.decodeBitmap(source)
                                } else {
                                    val inputStream =
                                        requireActivity().contentResolver.openInputStream(uri)
                                    BitmapFactory.decodeStream(inputStream)
                                }
                            binding.imageView.setImageBitmap(secilenBitmap)
                        }
                    } catch (e: IOException) {
                        e.printStackTrace()
                    }
                }
            }

        permissionLauncher =
            registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
                if (granted) {
                    galeriyeGit()
                } else {
                    Toast.makeText(
                        requireContext(),
                        "İzin verilmedi",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
    }

    private fun kucukBitmapOlustur(bitmap: Bitmap, maxBoyut: Int): Bitmap {
        val oran = bitmap.width.toDouble() / bitmap.height.toDouble()
        val width: Int
        val height: Int

        if (oran > 1) {
            width = maxBoyut
            height = (width / oran).toInt()
        } else {
            height = maxBoyut
            width = (height * oran).toInt()
        }

        return Bitmap.createScaledBitmap(bitmap, width, height, true)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
        mDisposable.clear()
    }
}
