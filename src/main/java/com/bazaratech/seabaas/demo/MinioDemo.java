package com.bazaratech.seabaas.demo;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.minio.BucketExistsArgs;
import io.minio.GetPresignedObjectUrlArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.UploadObjectArgs;
import io.minio.errors.MinioException;
import io.minio.http.Method;

import java.io.IOException;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.util.concurrent.TimeUnit;

public class MinioDemo {
    public static void mainM(String[] args)
            throws IOException, NoSuchAlgorithmException, InvalidKeyException {
        final String  BUCKET_NAME = "loan-management";
        try {
            // Create a minioClient with the MinIO server playground, its access key and secret key.
            MinioClient minioClient =
                    MinioClient.builder()
                            //.endpoint("https://play.min.io")
                            //.credentials("Q3AM3UQ867SPQQA43P2F", "zuf+tfteSlswRu7BJ86wekitnifILbZam1KYY3TG")
                            .endpoint("https://minio.sterling.ng",9000,false)
                            .credentials("seabaasbuck", "seabaasbuck123")
                            .build();

            // Create 'loan-management' bucket if not exist.
            boolean found =
                    minioClient.bucketExists(BucketExistsArgs.builder().bucket(BUCKET_NAME).build());
            if (!found) {
                // Make a new bucket called 'loan-management'.
                minioClient.makeBucket(MakeBucketArgs.builder().bucket(BUCKET_NAME).build());
            } else {
                System.out.println("Bucket '"+BUCKET_NAME+"' already exists.");
            }

            var response = minioClient.uploadObject(
                    UploadObjectArgs.builder()
                            .bucket(BUCKET_NAME)
                            .object("STREET_TO_STREET_FEEDING_OPHANS.jpeg")
                            .filename("/Users/sakawabob/Downloads/STREET_TO_STREET_FEEDING_OPHANS.pdf")
                            .build());
            System.out.println("Successfully uploaded. | Object name: "+response.object()+" | eTag: "+response.etag()+" | :version "+response.versionId());

            //String publicUrl = minioClient.getPublicUrl("loan-management", fileName);

            String url  = minioClient.getPresignedObjectUrl(
                GetPresignedObjectUrlArgs.builder()
                        .method(Method.GET)
                        .bucket(BUCKET_NAME)
                        .object(response.object())
                        .expiry(7, TimeUnit.DAYS) // URL expiry duration
                        .build());

            System.out.println("FILE URL: "+url);

        } catch (MinioException e) {
            System.out.println("Error occurred: " + e);
            System.out.println("HTTP trace: " + e.httpTrace());
        }
    }
}
